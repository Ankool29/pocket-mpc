#include "synth.h"

#include <algorithm>

#include "plaits/dsp/voice.h"

namespace pm {

struct VoixSynth {
    plaits::Voice voix;
    char ram[16384];
    int track = -1;
    float note = 60.f, vel = 0.f, env = 0.f;
    bool gate = false, active = false;
    int pause = 0, etape = 0, restant = -1, silence = 0;
    uint32_t age = 0;
    // Plaits travaille toujours par blocs fixes (le FM 6 op. en a besoin) : on consomme ce tampon
    float tampon[plaits::kMaxBlockSize] = {};
    int lus = (int)plaits::kMaxBlockSize;
};

Synth::Synth() : voix(new VoixSynth[NB_VOIX_SYNTH]) {
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        stmlib::BufferAllocator al(voix[i].ram, sizeof(voix[i].ram));
        voix[i].voix.Init(&al);
    }
    const float defaut[NB_PARAMS_SYNTH] = {0.f, 8.f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 1.f, 0.005f, 0.3f, 0.7f, 0.3f, 0.8f, 0.f, 0.f, 0.f, 0.3f};
    for (int t = 0; t < SYNTH_TRACKS; ++t)
        for (int k = 0; k < NB_PARAMS_SYNTH; ++k) p[t][k].store(defaut[k]);
}

Synth::~Synth() = default;

void Synth::copierParams(const Synth& s) {
    for (int t = 0; t < SYNTH_TRACKS; ++t)
        for (int k = 0; k < NB_PARAMS_SYNTH; ++k) p[t][k].store(s.p[t][k].load());
}

int Synth::voixActives() const {
    int n = 0;
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) n += voix[i].active;
    return n;
}

void Synth::noteOn(int t, float note, float vel, int dureeImages) {
    if (!actif(t)) return;
    VoixSynth* v = nullptr;
    for (int i = 0; i < NB_VOIX_SYNTH && !v; ++i)  // même note déjà en cours : on la relance au lieu d'empiler une voix identique
        if (voix[i].active && voix[i].track == t && std::fabs(voix[i].note - note) < 0.01f) v = &voix[i];
    if (!v && p[t][S_MONO].load() >= 0.5f)  // mono : toujours la même voix pour la track
        for (int i = 0; i < NB_VOIX_SYNTH && !v; ++i)
            if (voix[i].active && voix[i].track == t) v = &voix[i];
    for (int i = 0; i < NB_VOIX_SYNTH && !v; ++i)
        if (!voix[i].active) v = &voix[i];
    if (!v) {  // vol de voix : d'abord une voix relâchée, puis la plus ancienne
        for (int i = 0; i < NB_VOIX_SYNTH; ++i)
            if (!voix[i].gate && (!v || voix[i].age < v->age)) v = &voix[i];
        if (!v)
            for (int i = 0; i < NB_VOIX_SYNTH; ++i)
                if (!v || voix[i].age < v->age) v = &voix[i];
    }
    v->pause = v->gate || v->track != t ? 1 : 0;  // la porte doit retomber pour relancer Plaits
    v->track = t;
    v->note = note;
    v->vel = std::clamp(vel, 0.f, 1.f);
    v->gate = true;
    v->active = true;
    v->etape = 0;
    v->restant = dureeImages;
    v->silence = 0;
    v->age = ++compteur;
}

void Synth::noteOff(int t, float note) {
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        VoixSynth& v = voix[i];
        if (v.active && v.gate && v.track == t && (std::isnan(note) || std::fabs(v.note - note) < 0.01f)) {
            v.gate = false;
            v.etape = 3;
        }
    }
}

void Synth::toutRelacher() {
    for (int i = 0; i < NB_VOIX_SYNTH; ++i)
        if (voix[i].active) { voix[i].gate = false; voix[i].etape = 3; }
}

void Synth::rendre(float* const* bus, bool* sonne, int n, float fs) {
    const float corr = 12.f * std::log2(48000.f / fs);  // Plaits est accordé pour 48 kHz
    plaits::Voice::Frame f[plaits::kMaxBlockSize];
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        VoixSynth& v = voix[i];
        if (!v.active) continue;
        const int t = v.track;
        if (t < 0 || t >= SYNTH_TRACKS || !actif(t)) { v.active = false; continue; }
        auto P = [&](int k) { return p[t][k].load(std::memory_order_relaxed); };
        const bool adsr = P(S_MODE_ENV) >= 0.5f;
        plaits::Patch patch{};
        patch.note = v.note + P(S_TRANSPO) + corr;
        patch.harmonics = std::clamp(P(S_HARMO), 0.f, 1.f);
        patch.timbre = std::clamp(P(S_TIMBRE) * (1.f - P(S_VEL_TIMBRE) * (1.f - v.vel)), 0.f, 1.f);
        patch.morph = std::clamp(P(S_MORPH), 0.f, 1.f);
        patch.engine = std::clamp((int)std::lround(P(S_MOTEUR)), 0, 23);
        patch.decay = std::clamp(P(S_DECLIN), 0.f, 1.f);
        patch.lpg_colour = std::clamp(P(S_COULEUR), 0.f, 1.f);
        plaits::Modulations m{};
        m.trigger_patched = true;
        m.level_patched = adsr;
        // Plaits sort un signal très chaud (prévu pour ±8 V) : -9 dB de marge pour que plusieurs voix ne saturent pas
        const float gain = 0.35f * P(S_VOLUME) * (0.35f + 0.65f * v.vel) / 32768.f, aux = std::clamp(P(S_AUX), 0.f, 1.f);
        float* b = bus[t];
        float pic = 0.f;
        constexpr int B = (int)plaits::kMaxBlockSize;
        for (int pos = 0; pos < n;) {
            if (v.lus >= B) {  // bloc suivant de Plaits, toujours de la même taille
                if (v.restant > 0 && (v.restant -= B) <= 0) { v.gate = false; v.etape = 3; v.restant = -1; }
                if (adsr) {
                    const float dt = B / fs;
                    switch (v.etape) {
                        case 0: v.env += dt / std::max(0.001f, P(S_ATT)); if (v.env >= 1.f) { v.env = 1.f; v.etape = 1; } break;
                        case 1: v.env -= dt * (1.f - P(S_SUS)) / std::max(0.001f, P(S_DEC)); if (v.env <= P(S_SUS)) { v.env = P(S_SUS); v.etape = 2; } break;
                        case 2: v.env = P(S_SUS); break;
                        default: v.env -= dt / std::max(0.005f, P(S_REL)); if (v.env < 0.f) v.env = 0.f; break;
                    }
                }
                m.level = v.env;
                m.trigger = (v.gate && v.pause == 0) ? 1.f : 0.f;
                if (v.pause > 0) --v.pause;
                v.voix.Render(patch, m, f, B);
                for (int j = 0; j < B; ++j) v.tampon[j] = ((1.f - aux) * f[j].out + aux * f[j].aux) * gain;
                v.lus = 0;
            }
            const int k = std::min(B - v.lus, n - pos);
            for (int j = 0; j < k; ++j) {
                const float s = v.tampon[v.lus + j];
                b[2 * (pos + j)] += s;
                b[2 * (pos + j) + 1] += s;
                pic = std::max(pic, std::fabs(s));
            }
            v.lus += k;
            pos += k;
        }
        sonne[t] = true;
        // Fin de voix : ADSR retombé, ou LPG silencieux depuis 0,3 s après la porte
        if (adsr ? (v.etape == 3 && v.env <= 0.f) : (!v.gate && (pic < 1e-4f ? (v.silence += n) > 0.3f * fs : (v.silence = 0, false))))
            v.active = false;
    }
}

}  // namespace pm
