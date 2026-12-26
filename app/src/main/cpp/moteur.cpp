#include "moteur.h"

#include <chrono>
#include <thread>

#include <cmath>

namespace pm {

static float valeurParDefaut(int k) {
    if (k == FIN || k == VOLUME || k == FILTRE || k == SUS || k == VMAX0) return 1.f;
    if (k >= COUCHE_BASE && ((k - COUCHE_BASE) % 4 == 0 || (k - COUCHE_BASE) % 4 == 3)) return 1.f;  // volume et vél. max des couches
    return k == REL ? 0.02f : 0.f;
}
static int64_t modulo(int64_t a, int64_t b) { int64_t r = a % b; return r < 0 ? r + b : r; }

// ---------- Réverbe ----------

void Reverbe::init(float fs) {
    static const int peignes[8] = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
    static const int passes[4] = {556, 441, 341, 225};
    const float k = fs / 44100.f;
    for (int i = 0; i < 8; ++i) {
        pg[i].b.assign((size_t)(peignes[i] * k), 0.f);
        pd[i].b.assign((size_t)((peignes[i] + 23) * k), 0.f);
    }
    for (int i = 0; i < 4; ++i) {
        ag[i].b.assign((size_t)(passes[i] * k), 0.f);
        ad[i].b.assign((size_t)((passes[i] + 23) * k), 0.f);
    }
}

void Reverbe::traiter(const float* in, float* out, int n, float taille, float amorti) {
    const float retour = std::clamp(taille, 0.f, 1.f) * 0.28f + 0.7f;
    const float am = std::clamp(amorti, 0.f, 1.f) * 0.4f;
    for (int i = 0; i < n; ++i) {
        float x = (in[2 * i] + in[2 * i + 1]) * 0.015f;
        float g = 0.f, d = 0.f;
        for (int k = 0; k < 8; ++k) {
            g += pg[k].traiter(x, retour, am);
            d += pd[k].traiter(x, retour, am);
        }
        for (int k = 0; k < 4; ++k) {
            g = ag[k].traiter(g);
            d = ad[k].traiter(d);
        }
        out[2 * i] += g;
        out[2 * i + 1] += d;
    }
}

// ---------- Moteur ----------

Moteur::Moteur() {
    for (int p = 0; p < NB_PADS; ++p) {
        actifs[p].store(nullptr);
        for (int c = 0; c < NB_COUCHES; ++c) couches[p][c].store(nullptr);
        relacheA[p] = -1;
        picPad[p].store(0.f);
        for (int k = 0; k < NB_PARAMS; ++k) params[p][k].store(valeurParDefaut(k));
    }
    for (int t = 0; t < NB_TRACKS; ++t) soloPads[t].store(false);
    for (int i = 0; i < NB_SEQ; ++i) sequences[i].store(nullptr);
    const float fxDefaut[NB_FX] = {0.6f, 0.5f, 72.f, 0.35f, 0.8f};
    for (int i = 0; i < NB_FX; ++i) fx[i].store(fxDefaut[i]);
    for (int t = 0; t < NB_TRACKS; ++t) {
        gainTrack[t].store(1.f); picTrack[t].store(0.f); velTrack[t].store(1.f);
        panTrack[t].store(0.f); revTrack[t].store(0.f); delTrack[t].store(0.f);
        for (int k = 0; k < NB_INSERTS; ++k) {
            insType[t][k].store(0);
            for (int j = 0; j < 4; ++j) insP[t][k][j].store(0.5f);
        }
    }
    clicFort = sonClic(true);
    clicFaible = sonClic(false);
    reverbe.init(48000.f);
    delG.assign(2 * 48000, 0.f);  // 2 s de délai
    delD.assign(2 * 48000, 0.f);
}

// ---------- Fil d'interface ----------

void Moteur::pousser(const Evenement& e) {
    std::lock_guard<std::mutex> l(verrou);
    // File pleine (très rare) : on attend que le fil audio la vide plutôt que de perdre
    // un événement (un relâchement perdu laisserait une note bloquée).
    for (int i = 0; i < 50 && !file.pousser(e); ++i) std::this_thread::sleep_for(std::chrono::milliseconds(1));
}

void Moteur::jouer(int pad, float velocite, float debut, float fin, float accord) {
    if (valide(pad)) pousser({JOUER, pad, velocite, debut, fin, accord, 0});
}

void Moteur::relacher(int pad, float accord) {
    if (valide(pad) && (noteOn(pad) || synth.actif(pad / PADS_PAR_TRACK))) pousser({RELACHER, pad, 0.f, -1.f, -1.f, accord});  // Note-on ou synthé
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

// Pré-écoute : une voix à part (pad -2), hors des tracks.
void Moteur::ecouter(std::shared_ptr<Echantillon> e) {
    std::lock_guard<std::mutex> l(verrou);
    auto ancien = std::move(proprioEcoute);
    proprioEcoute = std::move(e);
    actifEcoute.store(proprioEcoute.get(), std::memory_order_release);
    file.pousser({ECOUTER, -1, 0.f, -1.f, -1.f});
    if (ancien) retirer(std::move(ancien));
}

void Moteur::toutVider() {
    for (int i = 0; i < NB_BOUCLES; ++i) looper.vider(i);
    std::lock_guard<std::mutex> l(verrou);
    file.pousser({VIDER_TOUT, -1, 0.f, -1.f, -1.f});  // une seule commande : toutes les voix s'arrêtent net
    for (int p = 0; p < NB_PADS; ++p) {
        actifs[p].store(nullptr, std::memory_order_release);
        if (proprietaires[p]) retirer(std::move(proprietaires[p]));
        for (int c = 0; c < NB_COUCHES; ++c) {
            couches[p][c].store(nullptr, std::memory_order_release);
            if (proprioCouches[p][c]) retirer(std::move(proprioCouches[p][c]));
        }
        for (int k = 0; k < NB_PARAMS; ++k) params[p][k].store(valeurParDefaut(k));
    }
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

void Moteur::definirCouche(int pad, int c, std::shared_ptr<Echantillon> e) {
    if (!valide(pad) || c < 0 || c >= NB_COUCHES) return;
    std::lock_guard<std::mutex> l(verrou);
    auto ancien = std::move(proprioCouches[pad][c]);
    proprioCouches[pad][c] = std::move(e);
    couches[pad][c].store(proprioCouches[pad][c].get(), std::memory_order_release);
    file.pousser({COUPER_PAD, pad, 0.f, -1.f, -1.f});
    if (ancien) retirer(std::move(ancien));
}

void Moteur::copier(int src, int dst, float debut, float fin) {
    if (!valide(src) || !valide(dst)) return;
    std::lock_guard<std::mutex> l(verrou);
    auto e = proprietaires[src];
    if (!e) return;
    remplacer(dst, e);
    for (int c = 0; c < NB_COUCHES; ++c) {  // les couches suivent
        auto ancien = std::move(proprioCouches[dst][c]);
        proprioCouches[dst][c] = proprioCouches[src][c];
        couches[dst][c].store(proprioCouches[dst][c].get(), std::memory_order_release);
        if (ancien) retirer(std::move(ancien));
    }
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

void Moteur::publierSequence(int index, std::shared_ptr<Sequence> s) {
    if (index < 0 || index >= NB_SEQ) return;
    std::lock_guard<std::mutex> l(verrou);
    auto ancienne = std::move(proprioSeq[index]);
    proprioSeq[index] = std::move(s);
    sequences[index].store(proprioSeq[index].get(), std::memory_order_release);
    if (ancienne) retirer(std::move(ancienne));
}

void Moteur::publierSong(std::shared_ptr<Song> s) {
    std::lock_guard<std::mutex> l(verrou);
    auto ancienne = std::move(proprioSong);
    proprioSong = std::move(s);
    song.store(proprioSong.get(), std::memory_order_release);
    if (ancienne) retirer(std::move(ancienne));
}

// ---------- Rendu hors ligne ----------

void Moteur::reglerInsert(int t, int slot, int type, const float* p) {
    if (t < 0 || t >= NB_TRACKS || slot < 0 || slot >= NB_INSERTS) return;
    type = std::clamp(type, 0, (int)NB_TYPES_INSERT - 1);
    if (insertAMemoire(type) && !memIns[t][slot]) {
        memIns[t][slot].reset(new float[TAILLE_LIGNE]());
        ligneIns[t][slot].store(memIns[t][slot].get(), std::memory_order_release);
    }
    if (type == INS_GRANULAIRE && !memClouds[t][slot]) {
        memClouds[t][slot].reset(new CloudsIns());
        memClouds[t][slot]->init();
        cloudsIns[t][slot].store(memClouds[t][slot].get(), std::memory_order_release);
    }
    if (type >= INS_AW && insType[t][slot].load() != type) {  // effet neuf à chaque choix ou réactivation : pas de vieille traîne
        auto ancien = std::move(memAw[t][slot]);
        memAw[t][slot] = std::make_shared<AwIns>(type - INS_AW);
        awIns[t][slot].store(memAw[t][slot].get(), std::memory_order_release);
        if (ancien) {
            std::lock_guard<std::mutex> l(verrou);
            retirer(std::move(ancien));  // libéré après deux passages du fil audio
        }
    }
    for (int k = 0; k < NB_PARAMS_INSERT; ++k) insP[t][slot][k].store(std::clamp(p[k], 0.f, 1.f));
    insType[t][slot].store(type);
}

void Moteur::copierDepuis(Moteur& src) {
    std::lock_guard<std::mutex> l(src.verrou);
    for (int p = 0; p < NB_PADS; ++p) {
        proprietaires[p] = src.proprietaires[p];
        actifs[p].store(proprietaires[p].get());
        for (int c = 0; c < NB_COUCHES; ++c) {
            proprioCouches[p][c] = src.proprioCouches[p][c];
            couches[p][c].store(proprioCouches[p][c].get());
        }
        for (int k = 0; k < NB_PARAMS; ++k) params[p][k].store(src.params[p][k].load());
    }
    for (int i = 0; i < NB_SEQ; ++i) {
        proprioSeq[i] = src.proprioSeq[i];
        sequences[i].store(proprioSeq[i].get());
    }
    proprioSong = src.proprioSong;
    song.store(proprioSong.get());
    for (int i = 0; i < NB_FX; ++i) fx[i].store(src.fx[i].load());
    for (int t = 0; t < NB_TRACKS; ++t) {
        gainTrack[t].store(src.gainTrack[t].load());
        panTrack[t].store(src.panTrack[t].load());
        revTrack[t].store(src.revTrack[t].load());
        delTrack[t].store(src.delTrack[t].load());
        synth.copierParams(src.synth);
        for (int k = 0; k < NB_INSERTS; ++k) {
            float pp[NB_PARAMS_INSERT];
            for (int j = 0; j < NB_PARAMS_INSERT; ++j) pp[j] = src.insP[t][k][j].load();
            reglerInsert(t, k, src.insType[t][k].load(), pp);  // alloue aussi la mémoire des effets à retard
        }
        velTrack[t].store(src.velTrack[t].load());
        soloPads[t].store(src.soloPads[t].load());
    }
    seqDemandee.store(src.seqDemandee.load());
    looper.copierDepuis(src.looper);
}

static void versEntiers(const float* buf, int n, std::vector<int16_t>& res) {
    for (int i = 0; i < 2 * n; ++i) res.push_back((int16_t)std::lround(std::clamp(buf[i], -1.f, 1.f) * 32767.f));
}

std::vector<int16_t> Moteur::rendreHorsLigne(bool modeSongExport, int tours, float fs) {
    std::vector<int16_t> res;
    const Song* so = song.load();
    if (modeSongExport && (!so || so->etapes.empty())) return res;
    metronome.store(0);
    enregistrement.store(false);
    modeSong.store(modeSongExport);
    toursRestants = modeSongExport ? -1 : std::max(1, tours);
    file.pousser({DEMARRER, -1, 0.f, -1.f, -1.f});
    float buf[2 * BLOC_MAX];
    const int64_t max = (int64_t)(fs * 60 * 10);  // 10 minutes au plus
    int64_t images = 0, finQueue = -1;
    while (images < max) {
        rendre(buf, BLOC_MAX, fs);
        versEntiers(buf, BLOC_MAX, res);
        images += BLOC_MAX;
        if (!lecture) {  // fin : on laisse sonner la réverbe et le délai
            if (finQueue < 0) finQueue = images + (int64_t)(2.5f * fs);
            if (images >= finQueue) break;
        }
    }
    return res;
}

std::vector<int16_t> Moteur::rendreTrack(int seq, int track, float fs) {
    seq = std::clamp(seq, 0, NB_SEQ - 1);
    const Sequence* s = sequences[seq].load(std::memory_order_acquire);
    if (!s) return {};
    const double bpm = std::clamp((double)s->bpm, 20.0, 300.0);
    const int64_t L = (int64_t)std::llround(s->longueur * 60.0 / (bpm * (TICKS_MESURE / 4)) * fs);
    seqDemandee.store(seq);
    soloExport = track;
    std::vector<int16_t> tout = rendreHorsLigne(false, 2, fs);
    soloExport = -1;
    if (L <= 0 || (int64_t)tout.size() < 4 * L) return tout;
    return std::vector<int16_t>(tout.begin() + 2 * L, tout.begin() + 4 * L);
}

std::vector<int16_t> Moteur::rendrePad(int pad, float fs) {
    std::vector<int16_t> res;
    if (!valide(pad) || !actifs[pad].load()) return res;
    sansEffets = true;
    file.pousser({JOUER, pad, 1.f, -1.f, -1.f});
    float buf[2 * BLOC_MAX];
    const int64_t max = (int64_t)(fs * 60);
    int64_t images = 0;
    do {
        rendre(buf, BLOC_MAX, fs);
        versEntiers(buf, BLOC_MAX, res);
        images += BLOC_MAX;
    } while (voixActives() && images < max);
    return res;
}

// ---------- Fil audio ----------

const Sequence* Moteur::seqCourante() const {
    return sequences[lecture ? seqActive : seqDemandee.load()].load(std::memory_order_acquire);
}

bool Moteur::voixActives() const {
    for (const auto& v : voix)
        if (v.active) return true;
    return false;
}

Voix* Moteur::lancerVoix(const Echantillon* ech, int pad, float vol, float pan, float accord, float deb, float fin, float fs) {
    if (!ech || ech->images < 2) return nullptr;
    deb = std::clamp(deb, 0.f, 1.f);
    fin = std::clamp(fin, 0.f, 1.f);
    if (fin <= deb) return nullptr;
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
    v->s1[0] = v->s1[1] = v->s2[0] = v->s2[1] = 0.f;
    v->etape = 1;
    v->incAtt = 0.f;
    v->incDec = 1.f;
    v->sus = 1.f;
    v->boucle = false;
    v->inverse = false;
    v->debutPos = deb * dernier;
    v->age = ++horloge;
    v->active = true;
    return v;
}

void Moteur::demarrerVoix(const Evenement& e, float fs, bool suivre) {
    const int p = e.pad;
    if (synth.actif(p / PADS_PAR_TRACK)) {  // track keygroup jouée par Plaits
        synth.noteOn(p / PADS_PAR_TRACK, 60.f + e.accord, e.valeur * velTrack[p / PADS_PAR_TRACK].load());
        return;
    }
    if (std::lround(params[p][MODE].load()) == 2) {  // Toggle : une frappe lance, la suivante arrête
        for (auto& v : voix)
            if (v.active && v.pad == p && !v.relachee) { relacherPad(p, fs, relache(p)); return; }
    }
    if (params[p][POLY].load() >= 0.5f) relacherPad(p, fs, 0.005f);  // mono : coupe le son précédent du pad
    const long groupe = std::lround(params[p][GROUPE].load());
    if (groupe > 0) {  // groupe mute : coupe les autres pads du groupe dans la même track
        const int track = p / PADS_PAR_TRACK;
        for (auto& v : voix)
            if (v.active && !v.relachee && v.pad >= 0 && v.pad != p && v.pad / PADS_PAR_TRACK == track &&
                std::lround(params[v.pad][GROUPE].load()) == groupe) {
                v.relachee = true;
                v.pente = std::max(v.env, 1e-4f) / (0.005f * fs);
            }
    }
    float deb = e.debut >= 0.f ? e.debut : params[p][DEBUT].load();
    float fin = e.fin >= 0.f ? e.fin : params[p][FIN].load();
    const float vel = std::clamp(e.valeur * velTrack[p / PADS_PAR_TRACK].load(), 0.f, 1.f);
    const float accordPad = params[p][ACCORD].load() + params[p][FIN_ACCORD].load() / 100.f + e.accord;
    const int mode = (int)std::lround(params[p][MODE].load());
    const bool boucle = params[p][BOUCLE].load() >= 0.5f && mode != 0;
    // Prépare une voix : enveloppe, lecture inversée, boucle.
    auto preparer = [&](Voix* v) {
        if (!v) return;
        const float att = params[p][ATT].load(), dec = params[p][DEC].load();
        v->sus = std::clamp(params[p][SUS].load(), 0.f, 1.f);
        v->incDec = dec > 0.f ? (1.f - v->sus) / (dec * fs) : 1.f;
        if (att > 0.f) {
            v->env = 0.f;
            v->etape = 0;
            v->incAtt = 1.f / (att * fs);
        }
        if (boucle) {
            v->boucle = true;
            v->debBoucle = std::clamp((double)params[p][DEBUT_BOUCLE].load() * (double)(v->ech->images - 1), v->debutPos, v->fin - 2.0);
            if (v->debBoucle < v->debutPos) v->boucle = false;
        }
        if (params[p][INVERSE].load() >= 0.5f) {  // lecture à l'envers, de la fin vers le début
            v->inverse = true;
            v->pos = v->fin - 1e-6;
            v->pas = -v->pas;
        }
    };
    // Couches : 0 = le son du pad, 1..3 = couches en plus.
    const Echantillon* sons[NB_COUCHES + 1] = {actifs[p].load(std::memory_order_acquire)};
    for (int c = 0; c < NB_COUCHES; ++c) sons[c + 1] = couches[p][c].load(std::memory_order_acquire);
    auto lancerCouche = [&](int c) {
        if (!sons[c]) return;
        if (c == 0) {
            preparer(lancerVoix(sons[0], p, params[p][VOLUME].load() * vel, params[p][PAN].load(), accordPad, deb, fin, fs));
        } else {
            const int b = COUCHE_BASE + 4 * (c - 1);
            preparer(lancerVoix(sons[c], p, params[p][VOLUME].load() * params[p][b].load() * vel, params[p][PAN].load(),
                                accordPad + params[p][b + 1].load(), 0.f, 1.f, fs));
        }
    };
    auto dansPlage = [&](int c) {
        const float mn = c == 0 ? params[p][VMIN0].load() : params[p][COUCHE_BASE + 4 * (c - 1) + 2].load();
        const float mx = c == 0 ? params[p][VMAX0].load() : params[p][COUCHE_BASE + 4 * (c - 1) + 3].load();
        return e.valeur >= mn - 1e-4f && e.valeur <= mx + 1e-4f;
    };
    int presentes[NB_COUCHES + 1], nb = 0;
    for (int c = 0; c <= NB_COUCHES; ++c)
        if (sons[c]) presentes[nb++] = c;
    switch ((int)std::lround(params[p][MODE_COUCHES].load())) {
        case 1:  // vélocité : les couches dont la plage contient la frappe
            for (int i = 0; i < nb; ++i)
                if (dansPlage(presentes[i])) lancerCouche(presentes[i]);
            break;
        case 2:  // cycle : une couche après l'autre
            if (nb > 0) lancerCouche(presentes[cycleCouche[p]++ % nb]);
            break;
        case 3:  // aléatoire
            if (nb > 0) {
                alea = alea * 1664525u + 1013904223u;
                lancerCouche(presentes[(alea >> 16) % nb]);
            }
            break;
        default:  // simultané : toutes les couches
            for (int i = 0; i < nb; ++i) lancerCouche(presentes[i]);
            break;
    }
    // Lecture simultanée : le pad déclenche aussi jusqu'à 4 autres pads de sa track.
    if (suivre) {
        const int base = p / PADS_PAR_TRACK * PADS_PAR_TRACK;
        for (int k = SIM1; k <= SIM4; ++k) {
            const int cible = (int)std::lround(params[p][k].load()) - 1;
            if (cible >= 0 && cible < PADS_PAR_TRACK && base + cible != p) {
                Evenement e2 = e;
                e2.pad = base + cible;
                e2.debut = e2.fin = -1.f;
                demarrerVoix(e2, fs, false);
            }
        }
    }
}

void Moteur::relacherPad(int pad, float fs, float duree) {
    for (auto& v : voix)
        if (v.active && v.pad == pad && !v.relachee) {
            v.relachee = true;
            v.pente = std::max(v.env, 1e-4f) / (duree * fs);
        }
}

bool Moteur::repeatsActifs() const {
    for (const auto& r : repeats)
        if (r.actif) return true;
    return false;
}

void Moteur::arreterInterne(float fs) {
    lecture = false;
    looper.surStop();
    for (int p = 0; p < NB_PADS; ++p)
        if (relacheA[p] >= 0) { relacherPad(p, fs, relache(p)); relacheA[p] = -1; }
    for (int i = 0; i < nbRelSynth; ++i) synth.noteOff(relSynth[i].t, relSynth[i].note);
    nbRelSynth = 0;
    nbRetards = 0;
}

void Moteur::traiterEvenements(float fs) {
    Evenement e;
    const bool enregistre = lecture && !songActif && enregistrement.load() && posTicks >= 0.0;
    while (file.tirer(e)) {
        switch (e.type) {
            case JOUER:
                demarrerVoix(e, fs);
                if (enregistre && e.debut < 0.f) {
                    int32_t tk; int64_t tr;
                    positionPourPad(e.pad, tk, tr);
                    frappes.pousser({tk, e.pad, e.valeur, tr, e.accord, 0, seqActive});
                }
                break;
            case RELACHER:
                if (valide(e.pad) && synth.actif(e.pad / PADS_PAR_TRACK)) synth.noteOff(e.pad / PADS_PAR_TRACK, std::isnan(e.accord) ? NAN : 60.f + e.accord);
                else relacherPad(e.pad, fs, relache(e.pad));
                if (valide(e.pad) && !synth.actif(e.pad / PADS_PAR_TRACK))
                    for (int k = SIM1; k <= SIM4; ++k) {
                        const int cible = (int)std::lround(params[e.pad][k].load()) - 1;
                        const int q = e.pad / PADS_PAR_TRACK * PADS_PAR_TRACK + cible;
                        if (cible >= 0 && cible < PADS_PAR_TRACK && q != e.pad) relacherPad(q, fs, relache(q));
                    }
                if (enregistre) {
                    int32_t tk; int64_t tr;
                    positionPourPad(e.pad, tk, tr);
                    frappes.pousser({tk, e.pad, -1.f, tr, std::isnan(e.accord) ? 0.f : e.accord, 0, seqActive});
                }
                break;
            case VIDER_TOUT:
                for (auto& v : voix) v.active = false;
                synth.toutRelacher();
                nbRelSynth = 0;
                lecture = false;
                break;
            case COUPER_PAD:  // le son va être libéré : coupure immédiate
                for (auto& v : voix)
                    if (v.active && v.pad == e.pad) v.active = false;
                break;
            case DECOMPTE:
                compteFini.store(false);
                compteActif = e.pad > 0;
                compteTotal = compteRestant = std::max(0, e.pad);
                compteAttente = 0.0;
                compteIntervalle = fs * 60.0 / std::clamp((double)e.valeur, 20.0, 300.0);
                compteAffiche.store(compteActif ? compteTotal : 0);
                break;
            case TOUT_COUPER:
                synth.toutRelacher();
                for (auto& v : voix)
                    if (v.active) { v.relachee = true; v.pente = 1.f / (0.005f * fs); }
                break;
            case DEMARRER: {
                lecture = true;
                looper.surPlay();
                if (compteActif) { compteActif = false; compteAffiche.store(0); }
                ++tour;
                etapeSong = 0;
                repetSong = 0;
                const Song* so = song.load(std::memory_order_acquire);
                songActif = modeSong.load() && so && !so->etapes.empty();
                seqActive = songActif ? std::clamp(so->etapes[0].first, 0, NB_SEQ - 1) : seqDemandee.load();
                {
                    constexpr int64_t M = 16 * TICKS_MESURE;  // multiple de toutes les longueurs de track
                    posAbs = ((posAbs + 1) / M + 1) * M - 1;
                origineLignes = posAbs + 1;  // les rangées du séquenceur partent du début à chaque PLAY
                origineAffichee.store(origineLignes);
                }
                // Juste avant le premier tick, pour qu'il soit joué dès le premier bloc.
                posTicks = (e.valeur > 0.5f && !songActif ? -TICKS_MESURE : 0) - 1e-7;
                break;
            }
            case ARRETER:
                arreterInterne(fs);
                break;
            case REPEAT_DEBUT:
                // Lecture arrêtée : l'horloge libre repart, la première répétition tombe une grille plus loin.
                // Arpège : la première note part tout de suite.
                if (!lecture && !repeatsActifs()) { posLibre = arpActif.load() ? -1e-6 : 1e-7; arpPas = 0; }
                repeats[e.voie] = {true, e.pad, e.valeur, e.accord, ++ordreRepeat};
                break;
            case REPEAT_FIN:
                repeats[e.voie].actif = false;
                break;
            case ECOUTER:
                for (auto& v : voix)
                    if (v.active && v.pad == -2) v.active = false;
                if (const Echantillon* ech = actifEcoute.load(std::memory_order_acquire)) lancerVoix(ech, -2, 0.8f, 0.f, 0.f, 0.f, 1.f, fs);
                break;
        }
    }
}

// Fin de boucle : séquence suivante (Song ou séquence demandée). Renvoie faux si la lecture s'arrête.
bool Moteur::finDeBoucle(float fs) {
    ++tour;
    if (toursRestants > 0 && --toursRestants == 0) { arreterInterne(fs); return false; }
    if (songActif) {
        const Song* so = song.load(std::memory_order_acquire);
        if (!so || so->etapes.empty() || etapeSong >= (int)so->etapes.size()) { arreterInterne(fs); return false; }
        if (++repetSong >= std::max(1, so->etapes[etapeSong].second)) {
            repetSong = 0;
            if (++etapeSong >= (int)so->etapes.size()) {
                const int b = boucleSong.load();
                if (b < 0 || b >= (int)so->etapes.size()) { arreterInterne(fs); return false; }
                etapeSong = b;
            }
        }
        seqActive = std::clamp(so->etapes[etapeSong].first, 0, NB_SEQ - 1);
    } else {
        seqActive = seqDemandee.load();  // changement de séquence en fin de boucle, comme sur la MPC
    }
    return true;
}

// Note Repeat : joue les pads tenus sur chaque point de la grille (avec le swing de la séquence).
void Moteur::declencherRepeats(int64_t t, float fs, bool enregistre) {
    if (!repeatsActifs()) { arpPas = 0; return; }
    const Sequence* s = seqCourante();
    const bool arp = arpActif.load();
    const int64_t g = arp ? arpGrille.load() : repeatGrille.load();
    const int64_t u = s ? std::max(1, s->swingUnite) : 24;
    const int64_t d = 2 * u * (s ? s->swing : 50) / 100 - u;  // retard des contretemps
    bool sur;
    if (d > 0 && modulo(t - d, 2 * u) == u) sur = modulo(t - d, g) == 0;  // contretemps swingué
    else sur = modulo(t, g) == 0 && !(d > 0 && modulo(t, 2 * u) == u);
    if (!sur) return;
    if (arp) {  // une seule note par pas, choisie parmi les notes tenues
        Repeat liste[NB_REPEATS * 4];
        int n = 0;
        for (const auto& r : repeats)
            if (r.actif) liste[n++] = r;
        if (arpMode.load() == 4) std::sort(liste, liste + n, [](const Repeat& a, const Repeat& b) { return a.ordre < b.ordre; });
        else std::sort(liste, liste + n, [](const Repeat& a, const Repeat& b) { return a.accord < b.accord; });
        const int base = n, oct = arpOctaves.load();
        for (int o = 1; o < oct; ++o)
            for (int i = 0; i < base; ++i) { liste[n] = liste[i]; liste[n].accord += 12.f * o; ++n; }
        int i;
        switch (arpMode.load()) {
            case 1: i = n - 1 - (int)(arpPas % n); break;
            case 2: { const int cycle = std::max(1, 2 * n - 2); const int k = (int)(arpPas % cycle); i = k < n ? k : cycle - k; break; }
            case 3: alea = alea * 1664525u + 1013904223u; i = (int)((alea >> 16) % n); break;
            default: i = (int)(arpPas % n); break;
        }
        ++arpPas;
        const Repeat& r = liste[i];
        const int64_t duree = std::max<int64_t>(1, (int64_t)(g * arpDuree.load()));
        const int t = r.pad / PADS_PAR_TRACK;
        if (synth.actif(t)) {
            synth.noteOn(t, 60.f + r.accord, r.velocite * velTrack[t].load());
            if (nbRelSynth < 64) relSynth[nbRelSynth++] = {ticksAbs + duree, t, 60.f + r.accord};
        } else {
            demarrerVoix({JOUER, r.pad, r.velocite, -1.f, -1.f, r.accord, 0}, fs);
            if (noteOn(r.pad)) relacheA[r.pad] = ticksAbs + duree;
        }
        if (enregistre) {
            int32_t tk; int64_t tr;
            positionPourPad(r.pad, tk, tr);
            frappes.pousser({tk, r.pad, r.velocite, tr, r.accord, 1, seqActive});
        }
        return;
    }
    for (const auto& r : repeats) {
        if (!r.actif) continue;
        if (synth.actif(r.pad / PADS_PAR_TRACK)) synth.noteOn(r.pad / PADS_PAR_TRACK, 60.f + r.accord, r.velocite * velTrack[r.pad / PADS_PAR_TRACK].load(), (int)(0.08f * fs));
        else demarrerVoix({JOUER, r.pad, r.velocite, -1.f, -1.f, r.accord, 0}, fs);
        if (noteOn(r.pad)) relacheA[r.pad] = ticksAbs + std::max<int64_t>(1, g / 2);
        if (enregistre) {
            int32_t tk; int64_t tr;
            positionPourPad(r.pad, tk, tr);
            frappes.pousser({tk, r.pad, r.velocite, tr, r.accord, 1, seqActive});
        }
    }
}

// Commun aux deux horloges : fin des notes Note-on.
void Moteur::avancerTick(float fs) {
    ++ticksAbs;
    for (int p = 0; p < NB_PADS; ++p)
        if (relacheA[p] >= 0 && ticksAbs >= relacheA[p]) { relacherPad(p, fs, relache(p)); relacheA[p] = -1; }
    for (int i = 0; i < nbRelSynth;)
        if (ticksAbs >= relSynth[i].tick) { synth.noteOff(relSynth[i].t, relSynth[i].note); relSynth[i] = relSynth[--nbRelSynth]; }
        else ++i;
    for (int i = 0; i < nbRetards;)
        if (ticksAbs >= retards[i].tick) { const NoteSeq n = retards[i].n; retards[i] = retards[--nbRetards]; jouerNote(n, fs, true); }
        else ++i;
}

// Un tick de séquence vient d'être atteint.
void Moteur::tick(int64_t t, float fs) {
    avancerTick(fs);
    const int m = metronome.load();
    if ((m == 2 || (m == 1 && (t < 0 || enregistrement.load()))) && t % PPQN == 0) {
        bool fort = t % TICKS_MESURE == 0;
        lancerVoix(fort ? clicFort.get() : clicFaible.get(), -1, t < 0 ? 0.6f : 0.45f, 0.f, 0.f, 0.f, 1.f, fs);
    }
    declencherRepeats(t, fs, t >= 0 && !songActif && enregistrement.load());
    if (t < 0) return;  // décompte
    if (t % TICKS_MESURE == 0) barreIci = true;
    ++posAbs;
    const Sequence* s = seqCourante();
    if (!s) return;
    auto chercher = [s](int64_t tk) {
        return std::lower_bound(s->notes.begin(), s->notes.end(), (int32_t)tk, [](const NoteSeq& n, int32_t v) { return n.tick < v; });
    };
    auto enLigne = [s](int pad) { return !s->ligneDe.empty() && s->ligneDe[pad] >= 0; };
    // Tracks qui suivent la longueur de la séquence
    for (auto it = chercher(t); it != s->notes.end() && it->tick == t; ++it) {
        if (!valide(it->pad) || s->longueurTrack[it->pad / PADS_PAR_TRACK] > 0 || it->sauterTour == tour || enLigne(it->pad)) continue;
        jouerNote(*it, fs);
    }
    // Rangées du séquenceur pas à pas : chaque note joue quand le pas courant de sa rangée est le sien
    for (const auto& l : s->lignes) {
        const int64_t P = std::max(1, l.pas);
        for (int32_t k : l.notes) {
            const NoteSeq& n = s->notes[k];
            const int64_t pasNote = (n.tick + P / 2) / P, micro = n.tick - pasNote * P;  // décalage fin autour du pas
            if (pasNote >= l.n) continue;
            const int64_t ta = posAbs - origineLignes - micro;
            if (ta < 0 || ta % P != 0) continue;
            if (pasLigne(l, ta / P) == pasNote) jouerNote(n, fs);
        }
    }
    // Tracks à longueur propre : elles bouclent sur leur propre durée
    for (int tr = 0; tr < NB_TRACKS; ++tr) {
        const int64_t lt = s->longueurTrack[tr];
        if (lt <= 0) continue;
        const int64_t tt = posAbs % lt, tourT = posAbs / lt;
        for (auto it = chercher(tt); it != s->notes.end() && it->tick == tt; ++it) {
            if (it->pad / PADS_PAR_TRACK != tr || it->sauterTour == tourT || enLigne(it->pad)) continue;
            jouerNote(*it, fs);
        }
    }
}

// Pas joué par une rangée au k-ième pas depuis le départ, selon son sens.
int Moteur::pasLigne(const Sequence::Ligne& l, int64_t k) const {
    const int64_t n = std::max(1, l.n);
    switch (l.sens) {
        case 1: return (int)(n - 1 - k % n);
        case 2: { const int64_t c = std::max<int64_t>(1, 2 * n - 2); const int64_t r = k % c; return (int)(r < n ? r : c - r); }
        case 3: { uint32_t h = (uint32_t)(k * 2654435761u) ^ (uint32_t)(l.pad * 40503u); h ^= h >> 13; h *= 0x5bd1e995u; h ^= h >> 15; return (int)(h % (uint32_t)n); }
        default: return (int)(k % n);
    }
}

void Moteur::jouerNote(const NoteSeq& n, float fs) { jouerNote(n, fs, false); }

void Moteur::jouerNote(const NoteSeq& n, float fs, bool brut) {
    if (!brut) {
        if (n.proba < 0.999f) {  // probabilité du pas
            alea = alea * 1664525u + 1013904223u;
            if ((alea >> 8) * (1.f / 16777216.f) >= n.proba) return;
        }
        if (n.ratchet > 1) {  // ratchet : r coups rapides dans la durée de la note
            const int r = std::min(n.ratchet, 8);
            const int64_t d = std::max<int64_t>(r, n.longueur > 0 ? n.longueur : PPQN / 4), sous = d / r;
            NoteSeq c = n;
            c.longueur = (int32_t)std::max<int64_t>(1, sous / 2);
            for (int i = 1; i < r && nbRetards < 64; ++i) retards[nbRetards++] = {ticksAbs + i * sous, c};
            jouerNote(c, fs, true);
            return;
        }
    }
    demarrerVoix({JOUER, n.pad, n.velocite, -1.f, -1.f, n.accord, 0}, fs);
    if (synth.actif(n.pad / PADS_PAR_TRACK)) {  // chaque note de synthé a son propre relâchement
        if (nbRelSynth < 64) relSynth[nbRelSynth++] = {ticksAbs + (n.longueur > 0 ? n.longueur : PPQN / 4), n.pad / PADS_PAR_TRACK, 60.f + n.accord};
    } else if (noteOn(n.pad) && n.longueur > 0) relacheA[n.pad] = ticksAbs + n.longueur;
}

// Position de lecture vue par la track du pad (sa propre boucle si elle a une longueur propre).
void Moteur::positionPourPad(int pad, int32_t& tk, int64_t& tourPad) const {
    const Sequence* s = seqCourante();
    const int64_t lt = (s && valide(pad)) ? s->longueurTrack[pad / PADS_PAR_TRACK] : 0;
    if (lt > 0 && posAbs >= 0) {
        tk = (int32_t)(posAbs % lt);
        tourPad = posAbs / lt;
    } else {
        tk = (int32_t)std::floor(posTicks);
        tourPad = tour;
    }
}

// Mélange les voix, avec le filtre de chaque pad (SVF passe-bas) et les envois vers la réverbe et le délai.
void Moteur::mixer(float* out, float* rev, float* del, int n, float fs) {
    for (int t = 0; t < NB_TRACKS; ++t) std::fill(busTrack[t], busTrack[t] + 2 * n, 0.f);
    for (auto& v : voix) {
        if (!v.active) continue;
        float er = 0.f, ed = 0.f, a1 = 0.f, a2 = 0.f, a3 = 0.f, gt = 1.f, gp = 1.f, pic = 0.f;
        bool filtre = false;
        const int tr = v.pad >= 0 ? v.pad / PADS_PAR_TRACK : -1;
        if (v.pad >= 0) {
            gt = gainTrack[tr].load();
            // Pad Mixer : pad coupé, ou un autre pad de la track en solo
            if (params[v.pad][MUTE].load() >= 0.5f || (soloPads[tr].load() && params[v.pad][SOLO].load() < 0.5f)) gp = 0.f;
            er = params[v.pad][ENV_REV].load() * gt;  // envois des pads : avant les inserts, coupés avec la track
            ed = params[v.pad][ENV_DEL].load() * gt;
            if (soloExport >= 0 && tr != soloExport) er = ed = 0.f;  // export d'une track seule
            trackSonne[tr] = true;
            float f = params[v.pad][FILTRE].load();
            if (f < 0.999f) {
                filtre = true;
                float fc = std::min(20.f * std::pow(1000.f, std::clamp(f, 0.f, 1.f)), 0.45f * fs);
                float g = std::tan(3.14159265f * fc / fs);
                float k = 2.f - 1.9f * std::clamp(params[v.pad][RESO].load(), 0.f, 1.f);
                a1 = 1.f / (1.f + g * (g + k));
                a2 = g * a1;
                a3 = g * a2;
            }
        }
        const float* d = v.ech->donnees.data();
        for (int i = 0; i < n; ++i) {
            if (v.boucle) {  // boucle entre le point de boucle et la fin
                if (!v.inverse && v.pos >= v.fin) v.pos = v.debBoucle + std::fmod(v.pos - v.fin, std::max(1.0, v.fin - v.debBoucle));
                else if (v.inverse && v.pos <= v.debBoucle) v.pos = v.fin - 1e-6;
            } else if (v.inverse ? v.pos <= v.debutPos : v.pos >= v.fin) { v.active = false; break; }
            if (v.relachee) {
                v.env -= v.pente;
                if (v.env <= 0.f) { v.active = false; break; }
            } else if (v.etape == 0) {
                v.env += v.incAtt;
                if (v.env >= 1.f) { v.env = 1.f; v.etape = 1; }
            } else if (v.etape == 1) {
                v.env -= v.incDec;
                if (v.env <= v.sus) {
                    v.env = v.sus;
                    v.etape = 2;
                    if (v.sus <= 0.f) { v.active = false; break; }  // maintien à zéro : le son s'arrête
                }
            }
            int64_t k = (int64_t)v.pos;
            float f = (float)(v.pos - (double)k);
            const float* a = d + 2 * k;
            float s[2] = {(a[0] + (a[2] - a[0]) * f) * v.gG * v.env, (a[1] + (a[3] - a[1]) * f) * v.gD * v.env};
            if (filtre) {
                for (int c = 0; c < 2; ++c) {
                    float v3 = s[c] - v.s2[c];
                    float v1 = a1 * v.s1[c] + a2 * v3;
                    float v2 = v.s2[c] + a2 * v.s1[c] + a3 * v3;
                    v.s1[c] = 2.f * v1 - v.s1[c];
                    v.s2[c] = 2.f * v2 - v.s2[c];
                    s[c] = v2;
                }
            }
            s[0] *= gp;
            s[1] *= gp;
            pic = std::max(pic, std::max(std::fabs(s[0]), std::fabs(s[1])) * gt);
            float* dst = tr >= 0 ? busTrack[tr] : busClic;  // les pads passent par le bus de leur track
            dst[2 * i] += s[0];
            dst[2 * i + 1] += s[1];
            if (er > 0.f) { rev[2 * i] += s[0] * er; rev[2 * i + 1] += s[1] * er; }
            if (ed > 0.f) { del[2 * i] += s[0] * ed; del[2 * i + 1] += s[1] * ed; }
            v.pos += v.pas;
        }
        if (v.pad >= 0 && pic > picPad[v.pad].load(std::memory_order_relaxed)) picPad[v.pad].store(pic, std::memory_order_relaxed);
    }
    // Voix de synthé (tracks keygroup Plaits), dans le bus de leur track.
    {
        float* bus[NB_TRACKS];
        for (int t = 0; t < NB_TRACKS; ++t) bus[t] = busTrack[t];
        synth.rendre(bus, trackSonne, n, fs);
    }
    // Niveau de chaque track avant ses inserts : clé des sidechains.
    const float* clesPtr[NB_TRACKS];
    for (int t = 0; t < NB_TRACKS; ++t) {
        for (int i = 0; i < n; ++i) cles[t][i] = std::max(std::fabs(busTrack[t][2 * i]), std::fabs(busTrack[t][2 * i + 1]));
        clesPtr[t] = cles[t];
    }
    const Sequence* seqTempo = seqCourante();
    const float bpmIns = (float)std::clamp(seqTempo ? (double)seqTempo->bpm : 120.0, 20.0, 300.0);
    // Bus des tracks : inserts, puis volume, balance et envois de la track (après les inserts).
    for (int t = 0; t < NB_TRACKS; ++t) {
        if (soloExport >= 0 && t != soloExport) { trackSonne[t] = false; continue; }
        bool inserts = false;
        for (int k = 0; k < NB_INSERTS; ++k) inserts |= insType[t][k].load(std::memory_order_relaxed) != 0;
        if (!trackSonne[t] && !inserts) continue;
        trackSonne[t] = false;
        float* b = busTrack[t];
        for (int k = 0; k < NB_INSERTS; ++k) {
            const int type = insType[t][k].load(std::memory_order_relaxed);
            if (type == 0) { etatsIns[t][k].type = -1; continue; }
            float p[NB_PARAMS_INSERT];
            for (int j = 0; j < NB_PARAMS_INSERT; ++j) p[j] = insP[t][k][j].load(std::memory_order_relaxed);
            CtxInsert ctx;
            ctx.ligne = ligneIns[t][k].load(std::memory_order_acquire);
            ctx.taille = TAILLE_LIGNE;
            ctx.clouds = cloudsIns[t][k].load(std::memory_order_acquire);
            ctx.aw = awIns[t][k].load(std::memory_order_acquire);
            ctx.cles = clesPtr;
            ctx.piste = t;
            ctx.bpm = bpmIns;
            traiterInsert(etatsIns[t][k], type, p, b, n, fs, ctx);
        }
        const float g = gainTrack[t].load(), bal = std::clamp(panTrack[t].load(), -1.f, 1.f);
        const float gG = g * (bal > 0.f ? 1.f - bal : 1.f), gD = g * (bal < 0.f ? 1.f + bal : 1.f);
        const float er = revTrack[t].load(), ed = delTrack[t].load();
        float pic = 0.f;
        for (int i = 0; i < n; ++i) {
            const float l = b[2 * i] * gG, r = b[2 * i + 1] * gD;
            out[2 * i] += l;
            out[2 * i + 1] += r;
            if (er > 0.f) { rev[2 * i] += l * er; rev[2 * i + 1] += r * er; }
            if (ed > 0.f) { del[2 * i] += l * ed; del[2 * i + 1] += r * ed; }
            pic = std::max(pic, std::max(std::fabs(l), std::fabs(r)));
        }
        if (pic > picTrack[t].load(std::memory_order_relaxed)) picTrack[t].store(pic, std::memory_order_relaxed);
    }
}

// Délai ping-pong calé sur le tempo.
void Moteur::traiterDelai(float* out, int n, double spt) {
    const size_t taille = delG.size();
    const size_t t = (size_t)std::clamp(fx[DEL_TICKS].load() * spt, 1.0, (double)(taille - 1));
    const float retour = std::clamp(fx[DEL_RETOUR].load(), 0.f, 0.95f);
    for (int i = 0; i < n; ++i) {
        size_t r = (delPos + taille - t) % taille;
        float oG = delG[r], oD = delD[r];
        delG[delPos] = (busDel[2 * i] + busDel[2 * i + 1]) * 0.5f + oD * retour;
        delD[delPos] = oG * retour;
        out[2 * i] += oG * 0.8f;
        out[2 * i + 1] += oD * 0.8f;
        if (++delPos >= taille) delPos = 0;
    }
}

// ---------- Rééchantillonnage et retour d'entrée ----------

void Moteur::resampleArmer(int maxImages, bool auPlay) {
    const int e = resEtat.load(std::memory_order_acquire);
    if (e == 1 || e == 2) return;
    resBuf.assign((size_t)std::max(1, maxImages) * 2, 0.f);  // fil d'interface : le fil audio n'y touche pas à l'arrêt
    resImages.store(0);
    resCrete.store(0.f);
    resStop.store(false);
    resAuPlay.store(auPlay);
    resEtat.store(1, std::memory_order_release);
}

std::vector<float> Moteur::resampleLire() {
    std::vector<float> r;
    if (resEtat.load(std::memory_order_acquire) != 3) return r;
    r.assign(resBuf.begin(), resBuf.begin() + 2 * (size_t)resImages.load());
    resEtat.store(0, std::memory_order_release);
    return r;
}

void Moteur::traiterResample(float* out, int n, float fs) {
    int e = resEtat.load(std::memory_order_acquire);
    if (e == 1) {
        if (resStop.exchange(false)) { resEtat.store(0, std::memory_order_release); return; }
        if (resAuPlay.load() && !lecture) return;
        resFs.store(fs);
        resEtat.store(2, std::memory_order_release);
        e = 2;
    }
    if (e != 2) return;
    const int pos = resImages.load(std::memory_order_relaxed);
    const int cap = (int)(resBuf.size() / 2);
    const int k = std::max(0, std::min(n, cap - pos));
    float c = resCrete.load() * 0.9f;
    for (int i = 0; i < 2 * k; ++i) { resBuf[2 * (size_t)pos + i] = out[i]; c = std::max(c, std::fabs(out[i])); }
    resCrete.store(c);
    resImages.store(pos + k, std::memory_order_release);
    if (pos + k >= cap || resStop.exchange(false) || (resAuPlay.load() && !lecture)) resEtat.store(3, std::memory_order_release);
}

void Moteur::monitorEcrire(const float* st, int images) {
    const uint32_t ecr = monEcr.load(std::memory_order_relaxed), lec = monLec.load(std::memory_order_acquire);
    if (ecr - lec + (uint32_t)images > MON_TAILLE) return;  // plein : on saute ce morceau
    for (int i = 0; i < images; ++i) {
        const uint32_t j = (ecr + (uint32_t)i) % MON_TAILLE;
        monBuf[2 * j] = st[2 * i];
        monBuf[2 * j + 1] = st[2 * i + 1];
    }
    monEcr.store(ecr + (uint32_t)images, std::memory_order_release);
}

void Moteur::lireEntree(int n) {
    n = std::min(n, ENTREE_MAX);
    std::fill(busEntree, busEntree + 2 * n, 0.f);
    const uint32_t ecr = monEcr.load(std::memory_order_acquire);
    uint32_t lec = monLec.load(std::memory_order_relaxed);
    if (ecr - lec > 4096) lec = ecr - 1024;  // trop de retard accumulé : on rattrape
    if (!monAmorce && ecr - lec >= 512) monAmorce = true;  // petite avance pour éviter les trous
    if (monAmorce) {
        const int k = (int)std::min<uint32_t>((uint32_t)n, ecr - lec);
        if (k < n) monAmorce = false;
        for (int i = 0; i < k; ++i) {
            const uint32_t j = (lec + (uint32_t)i) % MON_TAILLE;
            busEntree[2 * i] = monBuf[2 * j];
            busEntree[2 * i + 1] = monBuf[2 * j + 1];
        }
        lec += (uint32_t)k;
    }
    monLec.store(lec, std::memory_order_release);
}

void Moteur::mixerMonitor(float* out, int n) {
    if (!monitorAudible.load(std::memory_order_relaxed)) return;
    for (int i = 0; i < 2 * std::min(n, ENTREE_MAX); ++i) out[i] = std::clamp(out[i] + busEntree[i], -1.f, 1.f);
}

bool Moteur::looperArmer(int i, int mesures, bool entree, float fs) {
    if (i < 0 || i >= NB_BOUCLES) return false;
    const Sequence* s = seqCourante();
    const double bpm = std::clamp(s ? (double)s->bpm : 120.0, 20.0, 300.0);
    const int images = mesures > 0 ? (int)std::llround(mesures * (TICKS_MESURE / PPQN) * 60.0 / bpm * fs) : (int)(60 * fs);
    // Rien ne tourne : une mesure de décompte avant une prise calée
    bool seul = !lectureAffichee.load();
    const auto e = looper.etats(fs);
    for (int k = 0; k < NB_BOUCLES; ++k) seul = seul && e[8 * k] != Looper::LECTURE && e[8 * k] != Looper::DUB;
    const bool compte = mesures > 0 && seul;
    if (!looper.armer(i, mesures, images, entree, compte, (float)bpm)) return false;
    if (compte) decompte(TICKS_MESURE / PPQN, (float)bpm);
    return true;
}

// Clics du décompte (premier temps de chaque mesure plus fort), puis signal de départ un temps après le dernier.
void Moteur::avancerDecompte(int n, float fs) {
    if (!compteActif) return;
    if (compteAttente <= 0.0) {
        if (compteRestant > 0) {
            const bool fort = (compteTotal - compteRestant) % 4 == 0;
            lancerVoix(fort ? clicFort.get() : clicFaible.get(), -1, 0.6f, 0.f, 0.f, 0.f, 1.f, fs);
            compteAffiche.store(compteRestant);
            --compteRestant;
            compteAttente += compteIntervalle;
        } else {
            compteActif = false;
            compteAffiche.store(0);
            compteFini.store(true);
            looper.surDecompteFini();
        }
    }
    compteAttente -= n;
}

void Moteur::rendre(float* out, int n, float fs) {
    traiterEvenements(fs);
    avancerDecompte(n, fs);
    lireEntree(n);
    std::fill(out, out + 2 * n, 0.f);
    int fait = 0;
    while (fait < n) {
        int bloc = std::min(n - fait, BLOC_MAX);
        const Sequence* s = seqCourante();
        const double spt = fs * 60.0 / (std::clamp(s ? (double)s->bpm : 120.0, 20.0, 300.0) * PPQN);
        const bool libre = !lecture && repeatsActifs();
        double* pos = lecture ? &posTicks : (libre ? &posLibre : nullptr);
        // On découpe le bloc à chaque tick pour placer les notes à l'échantillon près.
        if (pos) bloc = std::min(bloc, std::max(1, (int)std::ceil((std::floor(*pos) + 1.0 - *pos) * spt)));
        float* o = out + 2 * fait;
        std::fill(busRev, busRev + 2 * bloc, 0.f);
        std::fill(busDel, busDel + 2 * bloc, 0.f);
        std::fill(busClic, busClic + 2 * bloc, 0.f);
        mixer(o, busRev, busDel, bloc, fs);
        if (!sansEffets) {
            reverbe.traiter(busRev, o, bloc, fx[REV_TAILLE].load(), fx[REV_AMORTI].load());
            traiterDelai(o, bloc, spt);
        }
        if (!sansEffets && soloExport < 0) looper.traiter(o, fait + bloc <= ENTREE_MAX ? busEntree + 2 * fait : nullptr, bloc, fs, lecture, barreIci);
        barreIci = false;
        for (int i = 0; i < 2 * bloc; ++i) o[i] += busClic[i];
        if (pos) {
            double avant = *pos;
            *pos += bloc / spt;
            if (std::floor(*pos) > std::floor(avant)) {
                if (lecture) {
                    bool continuer = true;
                    double L = s ? (double)s->longueur : 2.0 * TICKS_MESURE;
                    while (continuer && posTicks >= L) {
                        posTicks -= L;
                        continuer = finDeBoucle(fs);
                        const Sequence* s2 = seqCourante();
                        L = s2 ? (double)s2->longueur : 2.0 * TICKS_MESURE;
                    }
                    // Next Sequence à la mesure ou tout de suite : la position dans la mesure est gardée.
                    if (continuer && !songActif && posTicks >= 0) {
                        const int d = seqDemandee.load(), m = modeChangement.load();
                        if (d != seqActive && m > 0 && (m == 2 || (int64_t)std::floor(posTicks) % TICKS_MESURE == 0)) {
                            seqActive = d;
                            ++tour;
                            const Sequence* s3 = seqCourante();
                            posTicks = std::fmod(posTicks, s3 ? (double)s3->longueur : 2.0 * TICKS_MESURE);
                        }
                    }
                    if (continuer) tick((int64_t)std::floor(posTicks), fs);
                } else {
                    avancerTick(fs);
                    declencherRepeats((int64_t)std::floor(posLibre), fs, false);
                }
            }
        }
        fait += bloc;
    }
    // Volume général et saturation douce (linéaire jusqu'à ~0,5, plafond à 1).
    const float vol = fx[VOLUME_GENERAL].load();
    for (int i = 0; i < 2 * n; ++i) {
        float x = std::clamp(out[i] * vol, -1.5f, 1.5f);
        out[i] = x - x * x * x / 6.75f;
    }
    traiterResample(out, n, fs);
    mixerMonitor(out, n);  // l'entrée écoutée n'est pas rééchantillonnée
    tickAffiche.store(lecture ? (int64_t)std::floor(posTicks) : 0);
    tourAffiche.store(tour);
    absAffiche.store(posAbs);
    lectureAffichee.store(lecture);
    seqAffiche.store(lecture ? seqActive : seqDemandee.load());
    etapeAffiche.store(etapeSong);
    compteur.fetch_add(1, std::memory_order_release);
}

}  // namespace pm
