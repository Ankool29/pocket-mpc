#include "synth.h"

#include <algorithm>

#include "open303/rosic_Open303.h"
#include "plaits/dsp/voice.h"
#include "rings/dsp/part.h"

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

// Instruments monophoniques par track : une TB-303 et un Rings (polyphonie interne).
struct MonoTrack {
    rosic::Open303 tb;
    rings::Part part;
    uint16_t reverbe[32768];
    rings::PerformanceState ps{};
    bool strum = false;
    float vel = 1.f, fsActuelle = 0.f;
    int silence = 1 << 30, restant = -1, noteAuto = -1;
    float tampon[24] = {}, tamponD[24] = {};  // gauche (ou mono) et droite
    int lus = 24, poly = -1, modele = -1, attente = 0;  // derniers réglages envoyés à Rings (les changer le réinitialise)
    MonoTrack() {
        part.Init(reverbe);
        ps.internal_exciter = true;
        // Rings ne joue la première note qu'une fois configuré : on le chauffe à vide ici (hors fil audio)
        part.set_polyphony(4);
        part.set_model(rings::RESONATOR_MODEL_MODAL);
        poly = 4;
        modele = 0;
        rings::Patch pa{0.5f, 0.5f, 0.5f, 0.5f};
        float in[24] = {}, out[24], aux[24];
        for (int i = 0; i < 8; ++i) part.Process(ps, pa, in, out, aux, 24);
    }
};


// ---------- Polysynthé analogique (code maison) ----------

struct VoixVA {
    int track = -1;
    float note = 60.f, hauteur = 60.f, vel = 1.f;
    float env = 0.f, fenv = 0.f;
    int etape = 0, fetape = 0, restant = -1;
    bool gate = false, active = false;
    uint32_t age = 0;
    float ph[2][3] = {}, phSub = 0.f;
    float s[4] = {};  // états du filtre en échelle
    uint32_t bruit = 22222;
};

struct ChorusVA {
    float ligne[2048] = {};
    int pos = 0;
    float phase = 0.f, lfo = 0.f;
    int silence = 1 << 30;
};

namespace {
inline float polyBlep(float t, float dt) {
    if (t < dt) { t /= dt; return t + t - t * t - 1.f; }
    if (t > 1.f - dt) { t = (t - 1.f) / dt; return t * t + t + t + 1.f; }
    return 0.f;
}
// forme 0 : triangle, 1 : dent de scie, 2 : impulsion (largeur pw)
inline float oscVA(int forme, float ph, float dt, float pw) {
    if (forme == 0) return 4.f * std::fabs(ph - 0.5f) - 1.f;
    if (forme == 1) return 2.f * ph - 1.f - polyBlep(ph, dt);
    float v = ph < pw ? 1.f : -1.f;
    v += polyBlep(ph, dt);
    float p2 = ph - pw; if (p2 < 0.f) p2 += 1.f;
    v -= polyBlep(p2, dt);
    return v;
}
// Segment d'enveloppe ADSR (attaque linéaire, déclin et relâchement exponentiels)
inline void avancerEnv(float& env, int& etape, float att, float dec, float sus, float rel, float dt) {
    switch (etape) {
        case 0: env += dt / std::max(0.001f, att); if (env >= 1.f) { env = 1.f; etape = 1; } break;
        case 1: env = sus + (env - sus) * std::exp(-dt / std::max(0.003f, dec * 0.3f)); if (env - sus < 0.001f) { env = sus; etape = 2; } break;
        case 2: env = sus; break;
        default: env *= std::exp(-dt / std::max(0.003f, rel * 0.3f)); if (env < 0.0005f) env = 0.f; break;
    }
}
}  // namespace

void Synth::noteOnVA(int t, float note, float vel, int dureeImages) {
    VoixVA* v = nullptr;
    const bool monoT = p[t][S_MONO].load() >= 0.5f;
    for (int i = 0; i < NB_VOIX_SYNTH && !v; ++i)
        if (va[i].active && va[i].track == t && (monoT || std::fabs(va[i].note - note) < 0.01f)) v = &va[i];
    for (int i = 0; i < NB_VOIX_SYNTH && !v; ++i)
        if (!va[i].active) v = &va[i];
    if (!v) {
        for (int i = 0; i < NB_VOIX_SYNTH; ++i)
            if (!va[i].gate && (!v || va[i].age < v->age)) v = &va[i];
        if (!v)
            for (int i = 0; i < NB_VOIX_SYNTH; ++i)
                if (!v || va[i].age < v->age) v = &va[i];
    }
    const bool lie = v->active && v->gate && v->track == t;  // legato en mono : pas de nouvelle attaque
    if (!v->active || v->track != t || p[t][S_GLISSE].load() < 0.01f) v->hauteur = note;
    if (!v->active || v->track != t) { for (auto& s : v->s) s = 0.f; v->env = v->fenv = 0.f; }
    v->track = t;
    v->note = note;
    v->vel = std::clamp(vel, 0.f, 1.f);
    if (!lie || !monoT) { v->etape = 0; v->fetape = 0; }
    v->gate = true;
    v->active = true;
    v->restant = dureeImages;
    v->age = ++compteur;
    chorus[t].silence = 0;
}

void Synth::rendreVA(float* const* bus, bool* sonne, int n, float fs) {
    float mono[SYNTH_TRACKS][512];
    bool utilise[SYNTH_TRACKS] = {};
    n = std::min(n, 512);
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        VoixVA& v = va[i];
        if (!v.active) continue;
        const int t = v.track;
        if (t < 0 || t >= SYNTH_TRACKS || source(t) != SRC_VA) { v.active = false; continue; }
        if (!utilise[t]) { std::fill(mono[t], mono[t] + n, 0.f); utilise[t] = true; }
        auto P = [&](int k) { return p[t][k].load(std::memory_order_relaxed); };
        const int f1 = std::clamp((int)std::lround(P(S_A_FORME1)), 0, 2), f2 = std::clamp((int)std::lround(P(S_A_FORME2)), 0, 2);
        const float desacc = (P(S_A_DESACC) - 0.5f) * 1.f;  // ±0,5 demi-ton
        const float oct2 = std::round(P(S_A_OCT2)), mix = P(S_A_MIX), sub = P(S_A_SUB), bruit = P(S_A_BRUIT);
        const float uni = P(S_A_UNI) * 0.25f;  // écart des copies à l'unisson (demi-tons)
        const float k = 4.1f * P(S_A_RESO), drive = 1.f + 5.f * P(S_A_DRIVE);
        const float envf = (P(S_A_ENVF) - 0.5f) * 2.f * 7.f;  // ±7 octaves
        const float lfoF = P(S_A_LFO_FILT) * 3.f, lfoH = P(S_A_LFO_HAUT), lfoP = P(S_A_LFO_PWM) * 0.4f;
        const float velF = P(S_VEL_TIMBRE);
        const float gain = 0.3f * P(S_VOLUME) * (0.4f + 0.6f * v.vel);
        const float glisse = P(S_GLISSE) * 0.5f;
        const float coefGl = glisse > 0.005f ? 1.f - std::exp(-1.f / (glisse * fs)) : 1.f;
        const float lfo = std::sin(2.f * 3.14159265f * lfoPhase[t]);
        float pic = 0.f;
        for (int j = 0; j < n; ++j) {
            if (j % 16 == 0) {  // enveloppes et coefficients tous les 16 échantillons
                const float dt = std::min(16, n - j) / fs;
                if (v.restant > 0 && (v.restant -= 16) <= 0) { v.gate = false; v.etape = v.fetape = 3; v.restant = -1; }
                avancerEnv(v.env, v.etape, P(S_ATT), P(S_DEC), P(S_SUS), P(S_REL), dt);
                avancerEnv(v.fenv, v.fetape, P(S_A_FATT), P(S_A_FDEC), P(S_A_FSUS), P(S_A_FREL), dt);
            }
            v.hauteur += (v.note - v.hauteur) * coefGl;
            const float base = v.hauteur + P(S_TRANSPO) + lfoH * lfo;
            const float pw = std::clamp(0.5f - 0.45f * P(S_A_PW) + lfoP * lfo, 0.05f, 0.95f);
            float o = 0.f;
            const int copies = uni > 0.001f ? 3 : 1;
            for (int c = 0; c < copies; ++c) {
                const float ec = (c - 1) * uni * (copies > 1 ? 1.f : 0.f);
                for (int q = 0; q < 2; ++q) {
                    const float note = base + ec + (q ? oct2 + desacc : 0.f);
                    const float dt = std::min(0.45f, 440.f * std::pow(2.f, (note - 69.f) / 12.f) / fs);
                    float& ph = v.ph[q][c];
                    o += oscVA(q ? f2 : f1, ph, dt, pw) * (q ? mix : 1.f - mix) / copies;
                    ph += dt;
                    if (ph >= 1.f) ph -= 1.f;
                }
            }
            if (sub > 0.f) {
                const float dts = std::min(0.45f, 440.f * std::pow(2.f, (base - 12.f - 69.f) / 12.f) / fs);
                o += sub * (v.phSub < 0.5f ? 0.8f : -0.8f);
                v.phSub += dts; if (v.phSub >= 1.f) v.phSub -= 1.f;
            }
            if (bruit > 0.f) { v.bruit = v.bruit * 1664525u + 1013904223u; o += bruit * ((v.bruit >> 9) * (1.f / 4194304.f) - 1.f); }
            // Filtre en échelle 4 pôles (TPT), entrée saturée
            const float oct = 10.f * P(S_A_CUTOFF) + (P(S_A_KBD) * (v.hauteur - 60.f) / 12.f) + envf * v.fenv * (1.f - velF * (1.f - v.vel)) + lfoF * lfo;
            const float fc = std::clamp(20.f * std::pow(2.f, oct), 20.f, 0.45f * fs);
            const float g = std::tan(3.14159265f * fc / fs), G = g / (1.f + g);
            const float S = (G * G * G * v.s[0] + G * G * v.s[1] + G * v.s[2] + v.s[3]) / (1.f + g);
            float u = (std::tanh(o * drive * 0.5f) * 2.f / drive - k * S) / (1.f + k * G * G * G * G);
            for (int st = 0; st < 4; ++st) {
                const float w = (u - v.s[st]) * G;
                const float y = w + v.s[st];
                v.s[st] = y + w;
                u = y;
            }
            const float x = u * v.env * gain * (1.f + 0.3f * k);
            mono[t][j] += x;
            pic = std::max(pic, std::fabs(x));
        }
        if (v.etape == 3 && v.env <= 0.f) v.active = false;
    }
    // LFO des tracks et chorus stéréo
    for (int t = 0; t < SYNTH_TRACKS; ++t) {
        if (source(t) != SRC_VA) continue;
        lfoPhase[t] += p[t][S_A_LFO_VIT].load() * n / fs;
        lfoPhase[t] -= std::floor(lfoPhase[t]);
        ChorusVA& ch = chorus[t];
        if (!utilise[t]) {
            if (ch.silence > 4096) continue;
            std::fill(mono[t], mono[t] + n, 0.f);
        }
        ch.silence = utilise[t] ? 0 : ch.silence + n;
        const float m = p[t][S_A_CHORUS].load();
        float* b = bus[t];
        for (int j = 0; j < n; ++j) {
            const float x = mono[t][j];
            ch.ligne[ch.pos & 2047] = x;
            ch.phase += 0.5f / fs; if (ch.phase >= 1.f) ch.phase -= 1.f;
            float w[2];
            for (int c = 0; c < 2; ++c) {
                const float d = (0.007f + 0.003f * std::sin(2.f * 3.14159265f * (ch.phase + 0.5f * c))) * fs;
                const float r = (float)ch.pos - d;
                const int a = (int)std::floor(r);
                const float f = r - a;
                const float x0 = ch.ligne[a & 2047], x1 = ch.ligne[(a + 1) & 2047];
                w[c] = x0 + (x1 - x0) * f;
            }
            ++ch.pos;
            b[2 * j] += x * (1.f - 0.4f * m) + w[0] * 0.7f * m;
            b[2 * j + 1] += x * (1.f - 0.4f * m) + w[1] * 0.7f * m;
        }
        sonne[t] = true;
    }
}

Synth::Synth() : voix(new VoixSynth[NB_VOIX_SYNTH]), mono(new MonoTrack[SYNTH_TRACKS]), va(new VoixVA[NB_VOIX_SYNTH]), chorus(new ChorusVA[SYNTH_TRACKS]) {
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        stmlib::BufferAllocator al(voix[i].ram, sizeof(voix[i].ram));
        voix[i].voix.Init(&al);
    }
    const float defaut[NB_PARAMS_SYNTH] = {0.f, 8.f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 1.f, 0.005f, 0.3f, 0.7f, 0.3f, 0.8f, 0.f, 0.f, 0.f, 0.3f, 0.3f, 2.f, 0.f,
                                           1.f, 0.f, 1.f, 0.55f, 0.f, 0.5f, 0.f, 0.f, 0.55f, 0.2f, 0.7f, 0.5f, 0.2f, 0.005f, 0.4f, 0.3f, 0.4f, 4.f, 0.f, 0.f, 0.f, 0.f, 0.3f};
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
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) n += voix[i].active + va[i].active;
    return n;
}

void Synth::noteOn(int t, float note, float vel, int dureeImages) {
    if (!actif(t)) return;
    if (source(t) == SRC_VA) { noteOnVA(t, note, vel, dureeImages); return; }
    if (source(t) == SRC_303 || source(t) == SRC_RINGS) {
        MonoTrack& m = mono[t];
        m.silence = 0;
        m.vel = std::clamp(vel, 0.f, 1.f);
        if (source(t) == SRC_303) {
            const int n = std::clamp((int)std::lround(note), 0, 127);
            m.tb.noteOn(n, std::clamp((int)std::lround(vel * 127.f), 1, 127), 0.0);  // vélocité >= 100 : accent ; note tenue : slide
            if (dureeImages > 0) { m.restant = dureeImages; m.noteAuto = n; }
        } else {
            m.ps.note = note;
            m.strum = true;
        }
        return;
    }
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
    if (t >= 0 && t < SYNTH_TRACKS && source(t) == SRC_303) {
        if (std::isnan(note)) mono[t].tb.allNotesOff();
        else mono[t].tb.noteOn(std::clamp((int)std::lround(note), 0, 127), 0, 0.0);
        return;
    }
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        VoixVA& w = va[i];
        if (w.active && w.gate && w.track == t && (std::isnan(note) || std::fabs(w.note - note) < 0.01f || p[t][S_MONO].load() >= 0.5f)) {
            w.gate = false;
            w.etape = w.fetape = 3;
        }
    }
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        VoixSynth& v = voix[i];
        if (v.active && v.gate && v.track == t && (std::isnan(note) || std::fabs(v.note - note) < 0.01f)) {
            v.gate = false;
            v.etape = 3;
        }
    }
}

void Synth::toutRelacher() {
    for (int t = 0; t < SYNTH_TRACKS; ++t) mono[t].tb.allNotesOff();
    for (int i = 0; i < NB_VOIX_SYNTH; ++i)
        if (voix[i].active) { voix[i].gate = false; voix[i].etape = 3; }
    for (int i = 0; i < NB_VOIX_SYNTH; ++i)
        if (va[i].active) { va[i].gate = false; va[i].etape = va[i].fetape = 3; }
}

void Synth::rendre(float* const* bus, bool* sonne, int n, float fs) {
    rendreVA(bus, sonne, n, fs);
    const float corr = 12.f * std::log2(48000.f / fs);  // Plaits et Rings sont accordés pour 48 kHz
    // TB-303 et Rings : un instrument par track, par blocs fixes de 24 échantillons
    for (int t = 0; t < SYNTH_TRACKS; ++t) {
        const int src = source(t);
        if (src != SRC_303 && src != SRC_RINGS) continue;
        MonoTrack& m = mono[t];
        if (m.silence > (int)(2.f * fs)) continue;  // silencieux depuis 2 s : rien à calculer
        auto P = [&](int k) { return p[t][k].load(std::memory_order_relaxed); };
        float* b = bus[t];
        for (int pos = 0; pos < n;) {
            if (m.lus >= 24) {
                float pic = 0.f;
                if (src == SRC_303) {
                    if (m.fsActuelle != fs) { m.tb.setSampleRate(fs); m.fsActuelle = fs; }
                    m.tb.setCutoff(314.0 * std::pow(2394.0 / 314.0, (double)P(S_HARMO)) * 1.5);
                    m.tb.setResonance(100.0 * P(S_TIMBRE));
                    m.tb.setEnvMod(100.0 * P(S_MORPH));
                    m.tb.setDecay(200.0 + 1800.0 * P(S_DECLIN));
                    m.tb.setAccent(100.0 * P(S_COULEUR));
                    m.tb.setWaveform(P(S_AUX));
                    m.tb.setSlideTime(10.0 + 290.0 * P(S_GLISSE));
                    m.tb.setTuning(440.0 * std::pow(2.0, P(S_TRANSPO) / 12.0));
                    const float g = 0.45f * P(S_VOLUME);
                    for (int j = 0; j < 24; ++j) { m.tamponD[j] = m.tampon[j] = (float)m.tb.getSample() * g; pic = std::max(pic, std::fabs(m.tampon[j])); }
                    if (m.restant > 0 && (m.restant -= 24) <= 0) { m.tb.noteOn(m.noteAuto, 0, 0.0); m.restant = -1; }
                } else {
                    static const int polys[3] = {1, 2, 4};
                    const int poly = polys[std::clamp((int)std::lround(P(S_POLY_RINGS)), 0, 2)];
                    const int modele = std::clamp((int)std::lround(P(S_MODELE_RINGS)), 0, 5);
                    const bool change = poly != m.poly || modele != m.modele;
                    if (poly != m.poly) { m.part.set_polyphony(poly); m.poly = poly; }
                    if (modele != m.modele) { m.part.set_model((rings::ResonatorModel)modele); m.modele = modele; }
                    rings::Patch pa;
                    pa.structure = std::clamp(P(S_HARMO), 0.f, 1.f);
                    pa.brightness = std::clamp(P(S_TIMBRE) * (1.f - P(S_VEL_TIMBRE) * (1.f - m.vel)), 0.f, 1.f);
                    pa.damping = std::clamp(P(S_MORPH), 0.f, 1.f);
                    pa.position = std::clamp(P(S_DECLIN), 0.f, 1.f);
                    m.ps.tonic = corr + P(S_TRANSPO);
                    // Après un changement de modèle, Rings se reconfigure : la note attend quelques blocs
                    if (change) m.attente = 4;
                    m.ps.strum = m.strum && m.attente == 0;
                    if (m.attente > 0) --m.attente; else m.strum = false;
                    float in[24] = {}, out[24], aux[24];
                    m.part.Process(m.ps, pa, in, out, aux, 24);
                    // Les voix se partagent les sorties ODD et EVEN de Rings : largeur 0 = mono, 1 = une sortie de chaque côté
                    const float g = 0.6f * P(S_VOLUME), w = std::clamp(P(S_AUX), 0.f, 1.f);
                    for (int j = 0; j < 24; ++j) {
                        m.tampon[j] = (out[j] + aux[j] * (1.f - w)) * g;
                        m.tamponD[j] = (aux[j] + out[j] * (1.f - w)) * g;
                        pic = std::max(pic, std::max(std::fabs(m.tampon[j]), std::fabs(m.tamponD[j])));
                    }
                }
                m.silence = pic < 1e-4f ? m.silence + 24 : 0;
                m.lus = 0;
            }
            const int k = std::min(24 - m.lus, n - pos);
            for (int j = 0; j < k; ++j) {
                b[2 * (pos + j)] += m.tampon[m.lus + j];
                b[2 * (pos + j) + 1] += m.tamponD[m.lus + j];
            }
            m.lus += k;
            pos += k;
        }
        sonne[t] = true;
    }
    plaits::Voice::Frame f[plaits::kMaxBlockSize];
    for (int i = 0; i < NB_VOIX_SYNTH; ++i) {
        VoixSynth& v = voix[i];
        if (!v.active) continue;
        const int t = v.track;
        if (t < 0 || t >= SYNTH_TRACKS || source(t) != SRC_PLAITS) { v.active = false; continue; }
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
