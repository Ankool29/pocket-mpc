// Moteur audio de Pocket MPC : 64 pads (4 banques x 16), 32 voix, séquenceur, Note Repeat.
// Le fil d'interface envoie des événements ; le fil audio (Oboe) les lit sans verrou.
#pragma once
#include <algorithm>
#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <vector>

namespace pm {

constexpr int NB_PADS = 64;
constexpr int NB_VOIX = 32;
constexpr int NB_REPEATS = 10;           // un par doigt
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
};
struct Sequence {
    std::vector<NoteSeq> notes;
    int32_t longueur = 2 * TICKS_MESURE;
};

enum Param { DEBUT = 0, FIN, VOLUME, PAN, ACCORD, MODE, NB_PARAMS };
enum TypeEvt { JOUER = 0, RELACHER, COUPER_PAD, TOUT_COUPER, DEMARRER, ARRETER, REPEAT_DEBUT, REPEAT_FIN };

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
};

struct Repeat {
    bool actif = false;
    int pad = 0;
    float velocite = 1.f;
    float accord = 0.f;
};

class Moteur {
public:
    Moteur();
    // --- Fil d'interface : sons ---
    void jouer(int pad, float velocite, float debut = -1.f, float fin = -1.f, float accord = 0.f);
    void relacher(int pad);
    void toutCouper();
    void definir(int pad, std::shared_ptr<Echantillon> e);  // nullptr = vider
    void copier(int src, int dst, float debut, float fin);  // partage le son (chop)
    void regler(int pad, int param, float valeur);
    float lire(int pad, int param) const;
    std::shared_ptr<Echantillon> echantillon(int pad);
    // --- Fil d'interface : séquenceur et Note Repeat ---
    void publierSequence(std::shared_ptr<Sequence> s);
    void demarrerLecture(bool decompte);
    void arreterLecture();
    void definirTempo(float bpm) { tempo.store(std::clamp(bpm, 20.f, 300.f)); }
    void definirEnregistrement(bool v) { enregistrement.store(v); }
    void definirMetronome(bool v) { metronome.store(v); }
    void definirSwing(int unite, int pourcent) { swingUnite.store(std::max(1, unite)); swing.store(pourcent); }
    void definirRepeat(int grille) { repeatGrille.store(std::max(1, grille)); }
    void repeatDebut(int voie, int pad, float velocite, float accord);
    void repeatFin(int voie);
    int64_t positionTick() const { return tickAffiche.load(); }
    int64_t positionTour() const { return tourAffiche.load(); }
    bool enLecture() const { return lectureAffichee.load(); }
    bool lireFrappe(Frappe& f) { return frappes.tirer(f); }
    // --- Fil audio ---
    void rendre(float* sortie, int images, float frequenceSortie);

private:
    static bool valide(int pad) { return pad >= 0 && pad < NB_PADS; }
    void pousser(const Evenement& e);
    void remplacer(int pad, std::shared_ptr<Echantillon> e);
    void retirer(std::shared_ptr<const void> p);
    void nettoyer();
    void traiterEvenements(float fs);
    void lancerVoix(const Echantillon* ech, int pad, float vol, float pan, float accord, float deb, float fin, float fs);
    void demarrerVoix(const Evenement& e, float fs);
    void relacherPad(int pad, float fs, float duree);
    void mixer(float* out, int n);
    void avancerTick(float fs);
    void tick(int64_t t, float fs);
    void declencherRepeats(int64_t t, float fs, bool enregistre);
    bool repeatsActifs() const;

    struct Retraite { std::shared_ptr<const void> p; uint64_t epoque; };

    std::atomic<const Echantillon*> actifs[NB_PADS];
    std::atomic<float> params[NB_PADS][NB_PARAMS];
    std::shared_ptr<Echantillon> proprietaires[NB_PADS];
    std::shared_ptr<Sequence> proprioSequence;
    std::atomic<const Sequence*> sequence{nullptr};
    std::shared_ptr<Echantillon> clicFort, clicFaible;
    std::vector<Retraite> retraites;
    std::mutex verrou;
    FileSPSC<Evenement, 1024> file;
    FileSPSC<Frappe, 1024> frappes;
    std::atomic<uint64_t> compteur{0};
    std::atomic<float> tempo{120.f};
    std::atomic<bool> enregistrement{false}, metronome{true};
    std::atomic<int> swingUnite{24}, swing{50}, repeatGrille{24};
    std::atomic<int64_t> tickAffiche{0}, tourAffiche{0};
    std::atomic<bool> lectureAffichee{false};

    // Fil audio uniquement
    Voix voix[NB_VOIX];
    Repeat repeats[NB_REPEATS];
    uint32_t horloge = 0;
    bool lecture = false;
    double posTicks = 0;   // position dans la boucle
    double posLibre = 0;   // horloge de Note Repeat quand la lecture est arrêtée
    int64_t tour = 0, ticksAbs = 0;
    int64_t relacheA[NB_PADS];
};

// Sons synthétisés, voir kit.cpp
std::shared_ptr<Echantillon> sonKit(int indice);
std::shared_ptr<Echantillon> sonClic(bool fort);

}  // namespace pm
