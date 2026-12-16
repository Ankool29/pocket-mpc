#include "moteur.h"

#include <cmath>

namespace pm {

static float valeurParDefaut(int k) { return (k == FIN || k == VOLUME) ? 1.f : 0.f; }
static int64_t modulo(int64_t a, int64_t b) { int64_t r = a % b; return r < 0 ? r + b : r; }

Moteur::Moteur() {
    for (int p = 0; p < NB_PADS; ++p) {
        actifs[p].store(nullptr);
        relacheA[p] = -1;
        for (int k = 0; k < NB_PARAMS; ++k) params[p][k].store(valeurParDefaut(k));
    }
    clicFort = sonClic(true);
    clicFaible = sonClic(false);
}

// ---------- Fil d'interface ----------

void Moteur::pousser(const Evenement& e) {
    std::lock_guard<std::mutex> l(verrou);
    file.pousser(e);
}

void Moteur::jouer(int pad, float velocite, float debut, float fin, float accord) {
    if (valide(pad)) pousser({JOUER, pad, velocite, debut, fin, accord, 0});
}

void Moteur::relacher(int pad) {
    if (valide(pad) && params[pad][MODE].load() >= 0.5f) pousser({RELACHER, pad, 0.f, -1.f, -1.f});  // Note-on seulement
}

void Moteur::toutCouper() { pousser({TOUT_COUPER, -1, 0.f, -1.f, -1.f}); }
void Moteur::demarrerLecture(bool decompte) { pousser({DEMARRER, -1, decompte ? 1.f : 0.f, -1.f, -1.f}); }
void Moteur::arreterLecture() { pousser({ARRETER, -1, 0.f, -1.f, -1.f}); }

void Moteur::repeatDebut(int voie, int pad, float velocite, float accord) {
    if (valide(pad) && voie >= 0 && voie < NB_REPEATS) pousser({REPEAT_DEBUT, pad, velocite, -1.f, -1.f, accord, voie});
}
void Moteur::repeatFin(int voie) {
    if (voie >= 0 && voie < NB_REPEATS) pousser({REPEAT_FIN, -1, 0.f, -1.f, -1.f, 0.f, voie});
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
    if (ancien) retirer(std::move(ancien));
}

void Moteur::retirer(std::shared_ptr<const void> p) {
    retraites.push_back({std::move(p), compteur.load(std::memory_order_acquire)});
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

void Moteur::publierSequence(std::shared_ptr<Sequence> s) {
    std::lock_guard<std::mutex> l(verrou);
    auto ancienne = std::move(proprioSequence);
    proprioSequence = std::move(s);
    sequence.store(proprioSequence.get(), std::memory_order_release);
    if (ancienne) retirer(std::move(ancienne));
}

// ---------- Fil audio ----------

void Moteur::lancerVoix(const Echantillon* ech, int pad, float vol, float pan, float accord, float deb, float fin, float fs) {
    if (!ech || ech->images < 2) return;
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
    v->pad = pad;
    v->pos = deb * dernier;
    v->fin = fin * dernier;
    v->pas = (ech->frequence / fs) * std::pow(2.0, accord / 12.0);
    pan = std::clamp(pan, -1.f, 1.f);
    float ang = (pan + 1.f) * 0.78539816f;  // panoramique à puissance constante
    v->gG = vol * std::cos(ang) * 1.41421356f;
    v->gD = vol * std::sin(ang) * 1.41421356f;
    v->env = 1.f;
    v->pente = 0.f;
    v->relachee = false;
    v->age = ++horloge;
    v->active = true;
}

void Moteur::demarrerVoix(const Evenement& e, float fs) {
    const int p = e.pad;
    float deb = e.debut >= 0.f ? e.debut : params[p][DEBUT].load();
    float fin = e.fin >= 0.f ? e.fin : params[p][FIN].load();
    float vol = params[p][VOLUME].load() * std::clamp(e.valeur, 0.f, 1.f);
    lancerVoix(actifs[p].load(std::memory_order_acquire), p, vol, params[p][PAN].load(),
               params[p][ACCORD].load() + e.accord, deb, fin, fs);
}

void Moteur::relacherPad(int pad, float fs, float duree) {
    for (auto& v : voix)
        if (v.active && v.pad == pad && !v.relachee) {
            v.relachee = true;
            v.pente = 1.f / (duree * fs);
        }
}

bool Moteur::repeatsActifs() const {
    for (const auto& r : repeats)
        if (r.actif) return true;
    return false;
}

void Moteur::traiterEvenements(float fs) {
    Evenement e;
    const bool enregistre = lecture && enregistrement.load() && posTicks >= 0.0;
    while (file.tirer(e)) {
        switch (e.type) {
            case JOUER:
                demarrerVoix(e, fs);
                if (enregistre && e.debut < 0.f)
                    frappes.pousser({(int32_t)std::floor(posTicks), e.pad, e.valeur, tour, e.accord, 0});
                break;
            case RELACHER:
                relacherPad(e.pad, fs, 0.015f);
                if (enregistre) frappes.pousser({(int32_t)std::floor(posTicks), e.pad, -1.f, tour});
                break;
            case COUPER_PAD:  // le son va être libéré : coupure immédiate
                for (auto& v : voix)
                    if (v.active && v.pad == e.pad) v.active = false;
                break;
            case TOUT_COUPER:
                for (auto& v : voix)
                    if (v.active) { v.relachee = true; v.pente = 1.f / (0.005f * fs); }
                break;
            case DEMARRER:
                lecture = true;
                ++tour;
                // Juste avant le premier tick, pour qu'il soit joué dès le premier bloc.
                posTicks = (e.valeur > 0.5f ? -TICKS_MESURE : 0) - 1e-7;
                break;
            case ARRETER:
                lecture = false;
                for (int p = 0; p < NB_PADS; ++p)
                    if (relacheA[p] >= 0) { relacherPad(p, fs, 0.015f); relacheA[p] = -1; }
                break;
            case REPEAT_DEBUT:
                // Lecture arrêtée : l'horloge libre repart, la première répétition tombe une grille plus loin.
                if (!lecture && !repeatsActifs()) posLibre = 1e-7;
                repeats[e.voie] = {true, e.pad, e.valeur, e.accord};
                break;
            case REPEAT_FIN:
                repeats[e.voie].actif = false;
                break;
        }
    }
}

// Note Repeat : joue les pads tenus sur chaque point de la grille (avec le swing de la séquence).
void Moteur::declencherRepeats(int64_t t, float fs, bool enregistre) {
    if (!repeatsActifs()) return;
    const int64_t g = repeatGrille.load();
    const int64_t u = swingUnite.load();
    const int64_t d = 2 * u * swing.load() / 100 - u;  // retard des contretemps
    bool sur;
    if (d > 0 && modulo(t - d, 2 * u) == u) sur = modulo(t - d, g) == 0;  // contretemps swingué
    else sur = modulo(t, g) == 0 && !(d > 0 && modulo(t, 2 * u) == u);
    if (!sur) return;
    for (const auto& r : repeats) {
        if (!r.actif) continue;
        demarrerVoix({JOUER, r.pad, r.velocite, -1.f, -1.f, r.accord, 0}, fs);
        if (params[r.pad][MODE].load() >= 0.5f) relacheA[r.pad] = ticksAbs + std::max<int64_t>(1, g / 2);
        if (enregistre) frappes.pousser({(int32_t)t, r.pad, r.velocite, tour, r.accord, 1});
    }
}

// Commun aux deux horloges : fin des notes Note-on.
void Moteur::avancerTick(float fs) {
    ++ticksAbs;
    for (int p = 0; p < NB_PADS; ++p)
        if (relacheA[p] >= 0 && ticksAbs >= relacheA[p]) { relacherPad(p, fs, 0.015f); relacheA[p] = -1; }
}

// Un tick de séquence vient d'être atteint.
void Moteur::tick(int64_t t, float fs) {
    avancerTick(fs);
    if (metronome.load() && t % PPQN == 0) {
        bool fort = t % TICKS_MESURE == 0;
        lancerVoix(fort ? clicFort.get() : clicFaible.get(), -1, t < 0 ? 0.6f : 0.45f, 0.f, 0.f, 0.f, 1.f, fs);
    }
    declencherRepeats(t, fs, t >= 0 && enregistrement.load());
    if (t < 0) return;  // décompte
    const Sequence* s = sequence.load(std::memory_order_acquire);
    if (!s) return;
    auto it = std::lower_bound(s->notes.begin(), s->notes.end(), (int32_t)t,
                               [](const NoteSeq& n, int32_t v) { return n.tick < v; });
    for (; it != s->notes.end() && it->tick == t; ++it) {
        if (it->sauterTour == tour || !valide(it->pad)) continue;
        demarrerVoix({JOUER, it->pad, it->velocite, -1.f, -1.f, it->accord, 0}, fs);
        if (params[it->pad][MODE].load() >= 0.5f && it->longueur > 0) relacheA[it->pad] = ticksAbs + it->longueur;
    }
}

void Moteur::mixer(float* out, int n) {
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
            out[2 * i] += (a[0] + (a[2] - a[0]) * f) * v.gG * v.env;
            out[2 * i + 1] += (a[1] + (a[3] - a[1]) * f) * v.gD * v.env;
            v.pos += v.pas;
        }
    }
}

void Moteur::rendre(float* out, int n, float fs) {
    traiterEvenements(fs);
    std::fill(out, out + 2 * n, 0.f);
    int fait = 0;
    while (fait < n) {
        int bloc = n - fait;
        const bool libre = !lecture && repeatsActifs();
        if (lecture || libre) {
            // On découpe le bloc à chaque tick pour placer les notes à l'échantillon près.
            double& pos = lecture ? posTicks : posLibre;
            double spt = fs * 60.0 / ((double)tempo.load() * PPQN);
            double prochain = std::floor(pos) + 1.0;
            bloc = std::min(bloc, std::max(1, (int)std::ceil((prochain - pos) * spt)));
            mixer(out + 2 * fait, bloc);
            double avant = pos;
            pos += bloc / spt;
            if (std::floor(pos) > std::floor(avant)) {
                if (lecture) {
                    const Sequence* s = sequence.load(std::memory_order_acquire);
                    double L = s ? (double)s->longueur : 2.0 * TICKS_MESURE;
                    while (posTicks >= L) { posTicks -= L; ++tour; }
                    tick((int64_t)std::floor(posTicks), fs);
                } else {
                    avancerTick(fs);
                    declencherRepeats((int64_t)std::floor(posLibre), fs, false);
                }
            }
        } else {
            mixer(out + 2 * fait, bloc);
        }
        fait += bloc;
    }
    // Saturation douce de sortie (linéaire jusqu'à ~0,5, plafond à 1).
    for (int i = 0; i < 2 * n; ++i) {
        float x = std::clamp(out[i] * 0.8f, -1.5f, 1.5f);
        out[i] = x - x * x * x / 6.75f;
    }
    tickAffiche.store(lecture ? (int64_t)std::floor(posTicks) : 0);
    tourAffiche.store(tour);
    lectureAffichee.store(lecture);
    compteur.fetch_add(1, std::memory_order_release);
}

}  // namespace pm
