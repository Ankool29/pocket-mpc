#include "moteur.h"

#include <algorithm>
#include <cmath>

namespace pm {

static float valeurParDefaut(int k) { return (k == FIN || k == VOLUME) ? 1.f : 0.f; }

Moteur::Moteur() {
    for (int p = 0; p < NB_PADS; ++p) {
        actifs[p].store(nullptr);
        for (int k = 0; k < NB_PARAMS; ++k) params[p][k].store(valeurParDefaut(k));
    }
}

void Moteur::jouer(int pad, float velocite, float debut, float fin) {
    if (!valide(pad)) return;
    std::lock_guard<std::mutex> l(verrou);
    file.pousser({JOUER, pad, velocite, debut, fin});
}

void Moteur::relacher(int pad) {
    if (!valide(pad) || params[pad][MODE].load() < 0.5f) return;  // seulement en mode Note-on
    std::lock_guard<std::mutex> l(verrou);
    file.pousser({RELACHER, pad, 0.f, -1.f, -1.f});
}

void Moteur::toutCouper() {
    std::lock_guard<std::mutex> l(verrou);
    file.pousser({TOUT_COUPER, -1, 0.f, -1.f, -1.f});
}

void Moteur::definir(int pad, std::shared_ptr<Echantillon> e) {
    if (!valide(pad)) return;
    std::lock_guard<std::mutex> l(verrou);
    remplacer(pad, std::move(e));
}

// Verrou déjà pris. L'ancien son n'est libéré qu'après deux passages du fil audio,
// une fois les voix de ce pad coupées.
void Moteur::remplacer(int pad, std::shared_ptr<Echantillon> e) {
    auto ancien = std::move(proprietaires[pad]);
    proprietaires[pad] = e;
    actifs[pad].store(e.get(), std::memory_order_release);
    file.pousser({COUPER_PAD, pad, 0.f, -1.f, -1.f});
    if (ancien) retraites.push_back({std::move(ancien), compteur.load(std::memory_order_acquire)});
    nettoyer();
}

void Moteur::nettoyer() {
    uint64_t c = compteur.load(std::memory_order_acquire);
    retraites.erase(std::remove_if(retraites.begin(), retraites.end(),
                                   [c](const Retraite& r) { return c >= r.epoque + 2; }),
                    retraites.end());
}

void Moteur::copier(int src, int dst, float debut, float fin) {
    if (!valide(src) || !valide(dst)) return;
    std::lock_guard<std::mutex> l(verrou);
    auto e = proprietaires[src];
    if (!e) return;
    remplacer(dst, e);
    for (int k = VOLUME; k < NB_PARAMS; ++k) params[dst][k].store(params[src][k].load());
    params[dst][DEBUT].store(debut);
    params[dst][FIN].store(fin);
}

void Moteur::regler(int pad, int param, float valeur) {
    if (!valide(pad) || param < 0 || param >= NB_PARAMS) return;
    params[pad][param].store(valeur);
}

float Moteur::lire(int pad, int param) const {
    if (!valide(pad) || param < 0 || param >= NB_PARAMS) return 0.f;
    return params[pad][param].load();
}

std::shared_ptr<Echantillon> Moteur::echantillon(int pad) {
    if (!valide(pad)) return nullptr;
    std::lock_guard<std::mutex> l(verrou);
    return proprietaires[pad];
}

void Moteur::demarrerVoix(const Evenement& e, float fs) {
    const Echantillon* ech = actifs[e.pad].load(std::memory_order_acquire);
    if (!ech || ech->images < 2) return;
    float deb = e.debut >= 0.f ? e.debut : params[e.pad][DEBUT].load();
    float fin = e.fin >= 0.f ? e.fin : params[e.pad][FIN].load();
    deb = std::clamp(deb, 0.f, 1.f);
    fin = std::clamp(fin, 0.f, 1.f);
    if (fin <= deb) return;

    Voix* v = nullptr;
    for (auto& c : voix)
        if (!c.active) { v = &c; break; }
    if (!v) {  // toutes occupées : on prend la plus ancienne
        v = &voix[0];
        for (auto& c : voix)
            if (c.age < v->age) v = &c;
    }
    double dernier = (double)(ech->images - 1);
    v->ech = ech;
    v->pad = e.pad;
    v->pos = deb * dernier;
    v->fin = fin * dernier;
    v->pas = (ech->frequence / fs) * std::pow(2.0, params[e.pad][ACCORD].load() / 12.0);
    float vol = params[e.pad][VOLUME].load() * std::clamp(e.valeur, 0.f, 1.f);
    float pan = std::clamp(params[e.pad][PAN].load(), -1.f, 1.f);
    float ang = (pan + 1.f) * 0.78539816f;  // panoramique à puissance constante
    v->gG = vol * std::cos(ang) * 1.41421356f;
    v->gD = vol * std::sin(ang) * 1.41421356f;
    v->env = 1.f;
    v->pente = 0.f;
    v->relachee = false;
    v->age = ++horloge;
    v->active = true;
}

void Moteur::rendre(float* out, int n, float fs) {
    Evenement e;
    while (file.tirer(e)) {
        switch (e.type) {
            case JOUER: demarrerVoix(e, fs); break;
            case RELACHER:
                for (auto& v : voix)
                    if (v.active && v.pad == e.pad && !v.relachee) { v.relachee = true; v.pente = 1.f / (0.015f * fs); }
                break;
            case COUPER_PAD:  // le son va être libéré : coupure immédiate
                for (auto& v : voix)
                    if (v.active && v.pad == e.pad) v.active = false;
                break;
            case TOUT_COUPER:
                for (auto& v : voix)
                    if (v.active) { v.relachee = true; v.pente = 1.f / (0.005f * fs); }
                break;
        }
    }

    std::fill(out, out + 2 * n, 0.f);
    for (auto& v : voix) {
        if (!v.active) continue;
        const float* d = v.ech->donnees.data();
        for (int i = 0; i < n; ++i) {
            if (v.pos >= v.fin) { v.active = false; break; }
            if (v.relachee) {
                v.env -= v.pente;
                if (v.env <= 0.f) { v.active = false; break; }
            }
            int64_t k = (int64_t)v.pos;
            float f = (float)(v.pos - (double)k);
            const float* a = d + 2 * k;
            float g = a[0] + (a[2] - a[0]) * f;
            float dr = a[1] + (a[3] - a[1]) * f;
            out[2 * i] += g * v.gG * v.env;
            out[2 * i + 1] += dr * v.gD * v.env;
            v.pos += v.pas;
        }
    }
    // Saturation douce de sortie (linéaire jusqu'à ~0,5, plafond à 1).
    for (int i = 0; i < 2 * n; ++i) {
        float x = std::clamp(out[i] * 0.8f, -1.5f, 1.5f);
        out[i] = x - x * x * x / 6.75f;
    }
    compteur.fetch_add(1, std::memory_order_release);
}

}  // namespace pm
