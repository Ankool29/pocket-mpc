// Moteur de synthèse des tracks keygroup : voix Plaits (Mutable Instruments, licence MIT).
// 8 voix partagées entre les tracks, enveloppe LPG de Plaits ou ADSR, rendu dans le bus de la track.
#pragma once
#include <atomic>
#include <cmath>
#include <cstdint>
#include <memory>

namespace pm {

enum ParamSynth {
    S_SOURCE,      // 0 : sample du pad A1, 1 : Plaits, 2 : TB-303 (Open303), 3 : Rings
    S_MOTEUR,      // 0..23 (ordre de Plaits 1.2)
    S_HARMO, S_TIMBRE, S_MORPH,
    S_DECLIN, S_COULEUR,   // enveloppe LPG de Plaits
    S_MODE_ENV,            // 0 : LPG (percussif), 1 : ADSR
    S_ATT, S_DEC, S_SUS, S_REL,  // ADSR en secondes (maintien 0..1)
    S_VOLUME, S_MONO, S_TRANSPO, S_AUX, S_VEL_TIMBRE,
    S_GLISSE,        // TB-303 : temps de slide
    S_POLY_RINGS,    // Rings : 0 = 1 voix, 1 = 2, 2 = 4
    S_MODELE_RINGS,  // Rings : modèle de résonateur 0..5
    NB_PARAMS_SYNTH
};
constexpr int NB_VOIX_SYNTH = 8;
constexpr int SYNTH_TRACKS = 8;

struct VoixSynth;
struct MonoTrack;
enum SourceSynth { SRC_SAMPLE = 0, SRC_PLAITS, SRC_303, SRC_RINGS };

class Synth {
public:
    Synth();
    ~Synth();
    std::atomic<float> p[SYNTH_TRACKS][NB_PARAMS_SYNTH];
    bool actif(int t) const { return t >= 0 && t < SYNTH_TRACKS && p[t][S_SOURCE].load(std::memory_order_relaxed) >= 0.5f; }
    // Fil audio seulement :
    void noteOn(int t, float note, float vel, int dureeImages = -1);  // durée > 0 : relâchée toute seule
    void noteOff(int t, float note);                                   // note NaN : toutes les notes de la track
    void toutRelacher();
    void rendre(float* const* bus, bool* sonne, int n, float fs);
    void copierParams(const Synth& s);
    int voixActives() const;
    int source(int t) const { return (int)std::lround(p[t][S_SOURCE].load(std::memory_order_relaxed)); }
private:
    std::unique_ptr<VoixSynth[]> voix;
    std::unique_ptr<MonoTrack[]> mono;  // TB-303 et Rings : un instrument par track
    uint32_t compteur = 0;
};

}  // namespace pm
