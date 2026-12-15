// Moteur audio de Pocket MPC : 64 pads (4 banques x 16), 32 voix.
// Le fil d'interface envoie des événements ; le fil audio (Oboe) les lit sans verrou.
#pragma once
#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <vector>

namespace pm {

constexpr int NB_PADS = 64;
constexpr int NB_VOIX = 32;

// Son immuable une fois publié : stéréo entrelacée G D G D...
struct Echantillon {
    std::vector<float> donnees;
    int64_t images = 0;
    float frequence = 48000.f;
};

enum Param { DEBUT = 0, FIN, VOLUME, PAN, ACCORD, MODE, NB_PARAMS };
enum TypeEvt { JOUER = 0, RELACHER, COUPER_PAD, TOUT_COUPER };

struct Evenement {
    int type;
    int pad;
    float valeur;  // vélocité 0..1
    float debut;   // < 0 : réglage du pad
    float fin;
};

// File à un producteur (protégé par verrou) et un consommateur (fil audio).
class FileEvenements {
public:
    bool pousser(const Evenement& e) {
        int t = tete.load(std::memory_order_relaxed);
        int n = (t + 1) % TAILLE;
        if (n == queue.load(std::memory_order_acquire)) return false;
        tampon[t] = e;
        tete.store(n, std::memory_order_release);
        return true;
    }
    bool tirer(Evenement& e) {
        int q = queue.load(std::memory_order_relaxed);
        if (q == tete.load(std::memory_order_acquire)) return false;
        e = tampon[q];
        queue.store((q + 1) % TAILLE, std::memory_order_release);
        return true;
    }
private:
    static constexpr int TAILLE = 1024;
    Evenement tampon[TAILLE];
    std::atomic<int> tete{0}, queue{0};
};

struct Voix {
    bool active = false;
    int pad = -1;
    const Echantillon* ech = nullptr;
    double pos = 0, pas = 1, fin = 0;
    float gG = 0, gD = 0;
    float env = 1, pente = 0;
    bool relachee = false;
    uint32_t age = 0;
};

class Moteur {
public:
    Moteur();
    // Fil d'interface
    void jouer(int pad, float velocite, float debut = -1.f, float fin = -1.f);
    void relacher(int pad);
    void toutCouper();
    void definir(int pad, std::shared_ptr<Echantillon> e);  // nullptr = vider
    void copier(int src, int dst, float debut, float fin);  // partage le son (chop)
    void regler(int pad, int param, float valeur);
    float lire(int pad, int param) const;
    std::shared_ptr<Echantillon> echantillon(int pad);
    // Fil audio
    void rendre(float* sortie, int images, float frequenceSortie);

private:
    static bool valide(int pad) { return pad >= 0 && pad < NB_PADS; }
    void remplacer(int pad, std::shared_ptr<Echantillon> e);
    void demarrerVoix(const Evenement& e, float fs);
    void nettoyer();

    struct Retraite { std::shared_ptr<Echantillon> e; uint64_t epoque; };

    std::atomic<const Echantillon*> actifs[NB_PADS];
    std::atomic<float> params[NB_PADS][NB_PARAMS];
    std::shared_ptr<Echantillon> proprietaires[NB_PADS];
    std::vector<Retraite> retraites;
    std::mutex verrou;
    FileEvenements file;
    std::atomic<uint64_t> compteur{0};
    Voix voix[NB_VOIX];
    uint32_t horloge = 0;
};

// Kit d'usine synthétisé (16 sons), voir kit.cpp
std::shared_ptr<Echantillon> sonKit(int indice);

}  // namespace pm
