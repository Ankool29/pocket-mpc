// Moteur audio de Pocket MPC : 64 pads (4 banques x 16), 32 voix, 8 séquences + Song,
// Note Repeat, filtre par pad, réverbe et délai en envoi, rendu hors ligne (export WAV).
// Le fil d'interface envoie des événements ; le fil audio (Oboe) les lit sans verrou.
#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <memory>
#include <mutex>
#include <utility>
#include <vector>

#include "inserts.h"
#include "looper.h"
#include "synth.h"

namespace pm {

constexpr int NB_TRACKS = 8;
constexpr int PADS_PAR_TRACK = 64;              // 4 banques x 16 par track
constexpr int NB_PADS = NB_TRACKS * PADS_PAR_TRACK;
constexpr int NB_VOIX = 32;
constexpr int NB_REPEATS = 10;           // un par doigt
constexpr int NB_SEQ = 8;
constexpr int BLOC_MAX = 512;
constexpr int PPQN = 96;                 // ticks par noire
constexpr int TICKS_MESURE = 4 * PPQN;   // mesure en 4/4

// Son immuable une fois publié : stéréo entrelacée G D G D...
struct Echantillon {
    std::vector<float> donnees;
    int64_t images = 0;
    float frequence = 48000.f;
};

// Séquence immuable une fois publiée, notes triées par tick.
struct NoteSeq {
    int32_t tick;
    int32_t pad;
    float velocite;
    int32_t longueur;     // en ticks (utile en mode Note-on)
    int64_t sauterTour;   // tour où la note ne doit pas rejouer (elle vient d'être enregistrée)
    float accord = 0.f;   // demi-tons ajoutés au réglage du pad (16 Levels)
    float proba = 1.f;   // chance de jouer (séquenceur pas à pas)
    int32_t ratchet = 1;  // répétitions rapides dans la durée de la note
};
struct Sequence {
    std::vector<NoteSeq> notes;
    int32_t longueur = 2 * TICKS_MESURE;
    float bpm = 120.f;
    int swingUnite = 24;
    int swing = 50;
    int32_t longueurTrack[NB_TRACKS] = {};  // en ticks ; 0 : la track suit la longueur de la séquence
    // Rangées du séquenceur pas à pas (façon OXI One) : un pad (drum) ou la track (keygroup, pad de base)
    // boucle sur ses propres pas, dans son propre sens. 0 avant, 1 arrière, 2 aller-retour, 3 aléatoire.
    struct Ligne { int32_t pad, pas, n, sens; std::vector<int32_t> notes; };
    std::vector<Ligne> lignes;
    std::vector<int16_t> ligneDe;  // pad -> indice de sa rangée, -1 si aucune
};
// Song : suite d'étapes (séquence, répétitions)
struct Song {
    std::vector<std::pair<int, int>> etapes;
};

// MODE : 0 One-shot, 1 Note-on, 2 Toggle. POLY : 0 poly, 1 mono. GROUPE : groupe mute (0 = aucun).
// ATT, DEC, REL en secondes, SUS 0..1 (enveloppe de volume). FIN_ACCORD en centièmes de demi-ton.
enum Param { DEBUT = 0, FIN, VOLUME, PAN, ACCORD, MODE, FILTRE, RESO, ENV_REV, ENV_DEL,
             INVERSE, GROUPE, POLY, ATT, DEC, SUS, REL, FIN_ACCORD, MUTE, SOLO,
             BOUCLE, DEBUT_BOUCLE,        // boucle (Note-on et Toggle seulement), point de boucle 0..1
             MODE_COUCHES,                // 0 simultané, 1 vélocité, 2 cycle, 3 aléatoire
             SIM1, SIM2, SIM3, SIM4,      // lecture simultanée : pad de la track + 1 (0 = aucun)
             VMIN0, VMAX0,                // plage de vélocité de la couche 1 (le son du pad)
             COUCHE_BASE,                 // couches 2..4 : volume, accord, vél. min, vél. max (4 paramètres chacune)
             NB_PARAMS = COUCHE_BASE + 12 };
constexpr int NB_COUCHES = 3;  // couches en plus du son du pad
enum ParamFx { REV_TAILLE = 0, REV_AMORTI, DEL_TICKS, DEL_RETOUR, VOLUME_GENERAL, NB_FX };
enum TypeEvt { JOUER = 0, RELACHER, COUPER_PAD, TOUT_COUPER, DEMARRER, ARRETER, REPEAT_DEBUT, REPEAT_FIN, ECOUTER, VIDER_TOUT, DECOMPTE };

struct Evenement {
    int type;
    int pad;
    float valeur;        // vélocité 0..1 (ou décompte pour DEMARRER)
    float debut;         // < 0 : réglage du pad
    float fin;
    float accord = 0.f;  // demi-tons en plus
    int voie = 0;        // voie de Note Repeat
};

// Frappe enregistrée par le fil audio, lue par l'interface. Vélocité < 0 : relâchement.
struct Frappe {
    int32_t tick;
    int32_t pad;
    float velocite;
    int64_t tour;
    float accord = 0.f;
    int32_t exacte = 0;  // 1 : générée par Note Repeat, déjà sur la grille
    int32_t seq = 0;
};

// File à un producteur et un consommateur, sans verrou.
template <typename T, int TAILLE>
class FileSPSC {
public:
    bool pousser(const T& e) {
        int t = tete.load(std::memory_order_relaxed);
        int n = (t + 1) % TAILLE;
        if (n == queue.load(std::memory_order_acquire)) return false;
        tampon[t] = e;
        tete.store(n, std::memory_order_release);
        return true;
    }
    bool tirer(T& e) {
        int q = queue.load(std::memory_order_relaxed);
        if (q == tete.load(std::memory_order_acquire)) return false;
        e = tampon[q];
        queue.store((q + 1) % TAILLE, std::memory_order_release);
        return true;
    }
private:
    T tampon[TAILLE];
    std::atomic<int> tete{0}, queue{0};
};

struct Voix {
    bool active = false;
    int pad = -1;  // -1 : métronome
    const Echantillon* ech = nullptr;
    double pos = 0, pas = 1, fin = 0;
    float gG = 0, gD = 0;
    float env = 1, pente = 0;
    bool relachee = false;
    uint32_t age = 0;
    float s1[2] = {0, 0}, s2[2] = {0, 0};  // états du filtre
    int etape = 1;                         // enveloppe : 0 attaque, 1 déclin, 2 maintien
    float incAtt = 0, incDec = 0, sus = 1;
    bool inverse = false;
    double debutPos = 0;
    bool boucle = false;
    double debBoucle = 0;
};

struct Repeat {
    bool actif = false;
    int pad = 0;
    float velocite = 1.f;
    float accord = 0.f;
    uint32_t ordre = 0;  // ordre d'appui, pour l'arpège « ordre joué »
};

// Réverbe Freeverb (Jezar, domaine public)
class Reverbe {
public:
    void init(float fs);
    void traiter(const float* entree, float* sortie, int n, float taille, float amorti);
private:
    struct Peigne {
        std::vector<float> b;
        size_t i = 0;
        float filtre = 0;
        float traiter(float x, float retour, float amorti) {
            float y = b[i];
            filtre = y * (1.f - amorti) + filtre * amorti;
            b[i] = x + filtre * retour;
            if (++i >= b.size()) i = 0;
            return y;
        }
    };
    struct Passe {
        std::vector<float> b;
        size_t i = 0;
        float traiter(float x) {
            float bo = b[i];
            b[i] = x + bo * 0.5f;
            if (++i >= b.size()) i = 0;
            return bo - x;
        }
    };
    Peigne pg[8], pd[8];
    Passe ag[4], ad[4];
};

class Moteur {
public:
    Moteur();
    // --- Fil d'interface : sons ---
    void jouer(int pad, float velocite, float debut = -1.f, float fin = -1.f, float accord = 0.f);
    void relacher(int pad, float accord = NAN);
    void toutCouper();
    void definir(int pad, std::shared_ptr<Echantillon> e);  // nullptr = vider
    void definirCouche(int pad, int c, std::shared_ptr<Echantillon> e);  // couche 0..2 en plus du son du pad
    void reglerSynth(int t, int k, float v) { if (t >= 0 && t < NB_TRACKS && k >= 0 && k < NB_PARAMS_SYNTH) synth.p[t][k].store(v); }
    Synth synth;
    void ecouter(std::shared_ptr<Echantillon> e);
    // Rééchantillonnage : la sortie générale enregistrée dans un tampon préparé par l'interface.
    // État : 0 arrêt, 1 armé, 2 enregistre, 3 fini.
    void resampleArmer(int maxImages, bool auPlay);
    void resampleStop() { resStop.store(true, std::memory_order_release); }
    int resampleEtat() const { return resEtat.load(std::memory_order_acquire); }
    int resampleImages() const { return resImages.load(std::memory_order_acquire); }
    float resampleFs() const { return resFs.load(); }
    float resampleCrete() const { return resCrete.load(); }
    std::vector<float> resampleLire();  // copie du son, puis retour à l'arrêt
    // Retour d'entrée (monitoring) : le fil de l'enregistreur écrit, le fil audio lit.
    void monitorEcrire(const float* st, int images);
    void toutVider();  // nouveau projet : plus aucun son, réglages des pads par défaut           // pré-écoute du Browser (nullptr = arrêter)
    void copier(int src, int dst, float debut, float fin);  // partage le son (chop)
    void regler(int pad, int param, float valeur);
    float lire(int pad, int param) const;
    std::shared_ptr<Echantillon> echantillon(int pad);
    // --- Fil d'interface : séquences, Song, Note Repeat, effets ---
    void publierSequence(int index, std::shared_ptr<Sequence> s);
    void publierSong(std::shared_ptr<Song> s);
    void definirModeSong(bool v) { modeSong.store(v); }
    // Quand la séquence demandée remplace celle qui joue : 0 fin de boucle, 1 mesure suivante, 2 tout de suite.
    void definirChangement(int m) { modeChangement.store(std::clamp(m, 0, 2)); }
    // Étape où le Song repart après la dernière (-1 : il s'arrête).
    void definirBoucleSong(int e) { boucleSong.store(e); }
    void choisirSequence(int i) { seqDemandee.store(std::clamp(i, 0, NB_SEQ - 1)); }
    void demarrerLecture(bool decompte);
    void arreterLecture();
    void definirEnregistrement(bool v) { enregistrement.store(v); }
    void definirMetronome(int mode) { metronome.store(mode); }
    // Décompte du Sampler : [temps] clics au tempo [bpm] (0 = annuler).
    void decompte(int temps, float bpm) { pousser({DECOMPTE, temps, bpm, -1.f, -1.f}); }
    int decompteRestant() const { return compteAffiche.load(); }   // temps restants avant le départ (0 = aucun)
    bool decompteFini() { return compteFini.exchange(false); }
    Looper looper;
    /** Arme la boucle [i] : [mesures] au tempo de la séquence, ou 0 pour une prise libre (60 s au plus). */
    bool looperArmer(int i, int mesures, bool entree, float fs);
    std::atomic<bool> monitorAudible{false};  // entendre l'entrée (sinon elle ne sert qu'au looper)
    void definirRepeat(int grille) { repeatGrille.store(std::max(1, grille)); }
    // Arpégiateur : les notes tenues (voies de Note Repeat) sont jouées une par une.
    // mode 0 montant, 1 descendant, 2 montant-descendant, 3 aléatoire, 4 ordre joué ; durée = part de la grille.
    void definirArp(bool actif, int mode, int grille, int octaves, float duree) {
        arpMode.store(mode); arpGrille.store(std::max(1, grille)); arpOctaves.store(std::clamp(octaves, 1, 4));
        arpDuree.store(std::clamp(duree, 0.05f, 1.f)); arpActif.store(actif);
    }
    void repeatDebut(int voie, int pad, float velocite, float accord);
    void repeatFin(int voie);
    void reglerFx(int i, float v) { if (i >= 0 && i < NB_FX) fx[i].store(v); }
    // Mixage des tracks : gain effectif (volume, mute et solo déjà appliqués) et crête pour le vumètre
    void reglerTrack(int t, float gain) { if (t >= 0 && t < NB_TRACKS) gainTrack[t].store(gain); }
    // Mixer des tracks : balance (-1..1) et envois de la track, ajoutés à ceux des pads.
    // Insert [slot] de la track [t] : type (0 = aucun) et 6 paramètres normalisés.
    // Fil d'interface : alloue la mémoire de retard ou le granulaire la première fois qu'il en faut.
    void reglerInsert(int t, int slot, int type, const float* p);
    void reglerTrackMix(int t, float pan, float rev, float del) {
        if (t < 0 || t >= NB_TRACKS) return;
        panTrack[t].store(pan); revTrack[t].store(rev); delTrack[t].store(del);
    }
    void reglerVelociteTrack(int t, float v) { if (t >= 0 && t < NB_TRACKS) velTrack[t].store(v); }
    int64_t positionAbs() const { return absAffiche.load(); }
    // Pad Mixer : une track a-t-elle un pad en solo, et crête de chaque pad
    void reglerSoloPads(int t, bool v) { if (t >= 0 && t < NB_TRACKS) soloPads[t].store(v); }
    float lireNiveauPad(int p) { return valide(p) ? picPad[p].exchange(0.f) : 0.f; }
    float lireNiveau(int t) { return (t >= 0 && t < NB_TRACKS) ? picTrack[t].exchange(0.f) : 0.f; }
    int64_t positionTick() const { return tickAffiche.load(); }
    int64_t positionTour() const { return tourAffiche.load(); }
    bool enLecture() const { return lectureAffichee.load(); }
    int seqAffichee() const { return seqAffiche.load(); }
    int etapeAffichee() const { return etapeAffiche.load(); }
    bool lireFrappe(Frappe& f) { return frappes.tirer(f); }
    // --- Rendu hors ligne (sur un moteur à part, sans fil audio) ---
    void copierDepuis(Moteur& src);
    std::vector<int16_t> rendreHorsLigne(bool song, int tours, float fs);
    std::vector<int16_t> rendrePad(int pad, float fs);
    // Une track seule sur une boucle de la séquence (la 2e, pour garder la traîne de la 1re) : export vers la MPC
    std::vector<int16_t> rendreTrack(int seq, int track, float fs);
    int soloExport = -1;
    // --- Fil audio ---
    void rendre(float* sortie, int images, float frequenceSortie);

private:
    static bool valide(int pad) { return pad >= 0 && pad < NB_PADS; }
    void pousser(const Evenement& e);
    void remplacer(int pad, std::shared_ptr<Echantillon> e);
    void retirer(std::shared_ptr<const void> p);
    void nettoyer();
    const Sequence* seqCourante() const;
    void traiterEvenements(float fs);
    Voix* lancerVoix(const Echantillon* ech, int pad, float vol, float pan, float accord, float deb, float fin, float fs);
    bool noteOn(int p) const { return std::lround(params[p][MODE].load()) == 1; }
    float relache(int p) const { return std::max(0.005f, params[p][REL].load()); }
    void demarrerVoix(const Evenement& e, float fs, bool suivre = true);
    void relacherPad(int pad, float fs, float duree);
    void arreterInterne(float fs);
    bool finDeBoucle(float fs);
    void mixer(float* out, float* rev, float* del, int n, float fs);
    void traiterDelai(float* out, int n, double spt);
    void avancerTick(float fs);
    void tick(int64_t t, float fs);
    void declencherRepeats(int64_t t, float fs, bool enregistre);
    bool repeatsActifs() const;
    bool voixActives() const;

    struct Retraite { std::shared_ptr<const void> p; uint64_t epoque; };

    std::atomic<const Echantillon*> actifs[NB_PADS];
    std::atomic<float> params[NB_PADS][NB_PARAMS];
    std::shared_ptr<Echantillon> proprietaires[NB_PADS];
    std::shared_ptr<Echantillon> proprioCouches[NB_PADS][NB_COUCHES];
    std::atomic<const Echantillon*> couches[NB_PADS][NB_COUCHES];
    uint32_t cycleCouche[NB_PADS] = {}, alea = 12345u;  // fil audio
    std::shared_ptr<Sequence> proprioSeq[NB_SEQ];
    std::atomic<const Sequence*> sequences[NB_SEQ];
    std::shared_ptr<Song> proprioSong;
    std::atomic<const Song*> song{nullptr};
    std::shared_ptr<Echantillon> clicFort, clicFaible;
    std::shared_ptr<Echantillon> proprioEcoute;
    std::atomic<const Echantillon*> actifEcoute{nullptr};
    std::atomic<int> compteAffiche{0};
    std::atomic<bool> compteFini{false};
    bool compteActif = false;
    int compteRestant = 0, compteTotal = 0;
    double compteAttente = 0.0, compteIntervalle = 0.0;
    void avancerDecompte(int n, float fs);
    std::vector<float> resBuf;
    std::atomic<int> resEtat{0}, resImages{0};
    std::atomic<bool> resAuPlay{false}, resStop{false};
    std::atomic<float> resFs{48000.f}, resCrete{0.f};
    static constexpr uint32_t MON_TAILLE = 16384;  // images
    std::vector<float> monBuf = std::vector<float>(2 * MON_TAILLE);
    std::atomic<uint32_t> monEcr{0}, monLec{0};
    void traiterResample(float* out, int n, float fs);
    void mixerMonitor(float* out, int n);
    std::vector<Retraite> retraites;
    std::mutex verrou;
    FileSPSC<Evenement, 4096> file;
    FileSPSC<Frappe, 1024> frappes;
    std::atomic<uint64_t> compteur{0};
    std::atomic<bool> enregistrement{false}, modeSong{false};
    std::atomic<int> metronome{1};  // 0 : non, 1 : pendant REC et le décompte, 2 : toujours
    std::atomic<int> repeatGrille{24}, seqDemandee{0}, modeChangement{0}, boucleSong{-1};
    std::atomic<bool> arpActif{false};
    std::atomic<int> arpMode{0}, arpGrille{24}, arpOctaves{1};
    std::atomic<float> arpDuree{0.5f};
    uint32_t arpPas = 0, ordreRepeat = 0;  // fil audio
    std::atomic<float> fx[NB_FX];
    std::atomic<float> gainTrack[NB_TRACKS], picTrack[NB_TRACKS], velTrack[NB_TRACKS];
    std::atomic<float> panTrack[NB_TRACKS], revTrack[NB_TRACKS], delTrack[NB_TRACKS];
    static constexpr int NB_INSERTS = 4;
    struct Retard { int64_t tick; NoteSeq n; };
    Retard retards[64];
    int64_t origineLignes = 0;
    std::atomic<int64_t> origineAffichee{0};
public:
    int64_t origine() const { return origineAffichee.load(); }
private:
    int nbRetards = 0;  // coups de ratchet à venir (fil audio)
    void jouerNote(const NoteSeq& n, float fs, bool brut);
    int pasLigne(const Sequence::Ligne& l, int64_t k) const;
    struct RelSynth { int64_t tick; int t; float note; };
    RelSynth relSynth[64];
    int nbRelSynth = 0;  // relâchements programmés des notes de synthé (fil audio)
    std::atomic<int> insType[NB_TRACKS][NB_INSERTS];
    std::atomic<float> insP[NB_TRACKS][NB_INSERTS][NB_PARAMS_INSERT];
    std::unique_ptr<float[]> memIns[NB_TRACKS][NB_INSERTS];
    std::atomic<float*> ligneIns[NB_TRACKS][NB_INSERTS] = {};
    std::shared_ptr<AwIns> memAw[NB_TRACKS][NB_INSERTS];
    std::atomic<AwIns*> awIns[NB_TRACKS][NB_INSERTS] = {};
    std::unique_ptr<CloudsIns> memClouds[NB_TRACKS][NB_INSERTS];
    std::atomic<CloudsIns*> cloudsIns[NB_TRACKS][NB_INSERTS] = {};
    float cles[NB_TRACKS][BLOC_MAX];  // niveau de chaque track avant ses inserts (sidechain)
    EtatInsert etatsIns[NB_TRACKS][NB_INSERTS];  // fil audio seulement
    float busTrack[NB_TRACKS][2 * BLOC_MAX];
    bool trackSonne[NB_TRACKS] = {};
    std::atomic<int64_t> absAffiche{0};
    std::atomic<bool> soloPads[NB_TRACKS];
    std::atomic<float> picPad[NB_PADS];
    std::atomic<int64_t> tickAffiche{0}, tourAffiche{0};
    std::atomic<bool> lectureAffichee{false};
    std::atomic<int> seqAffiche{0}, etapeAffiche{0};

    // Fil audio uniquement
    Voix voix[NB_VOIX];
    Repeat repeats[NB_REPEATS];
    Reverbe reverbe;
    std::vector<float> delG, delD;
    size_t delPos = 0;
    float busRev[2 * BLOC_MAX], busDel[2 * BLOC_MAX];
    float busClic[2 * BLOC_MAX];  // métronome et pré-écoute : entendus, jamais mis en boucle
    static constexpr int ENTREE_MAX = 4096;
    float busEntree[2 * ENTREE_MAX];
    bool monAmorce = false, barreIci = false;
    void lireEntree(int n);
    uint32_t horloge = 0;
    bool lecture = false, songActif = false, sansEffets = false;
    int seqActive = 0, etapeSong = 0, repetSong = 0, toursRestants = -1;
    double posTicks = 0;   // position dans la boucle
    double posLibre = 0;   // horloge de Note Repeat quand la lecture est arrêtée
    int64_t tour = 0, ticksAbs = 0;
    int64_t posAbs = -1;  // ticks joués depuis PLAY, aligné sur 16 mesures (tracks à longueur propre)
    void positionPourPad(int pad, int32_t& tick, int64_t& tourPad) const;
    void jouerNote(const NoteSeq& n, float fs);
    int64_t relacheA[NB_PADS];
};

// Sons synthétisés, voir kit.cpp
std::shared_ptr<Echantillon> sonKit(int indice);
std::shared_ptr<Echantillon> sonClic(bool fort);

}  // namespace pm
