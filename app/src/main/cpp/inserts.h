// Effets d'insert des tracks : filtre, EQ 3 bandes, compresseur, saturation, bitcrusher.
// Tout se calcule dans le fil audio, sans allocation. Les 4 paramètres sont normalisés entre 0 et 1.
#pragma once
#include <algorithm>
#include <cmath>

namespace pm {

enum TypeInsert { INS_AUCUN = 0, INS_FILTRE, INS_EQ, INS_COMPRESSEUR, INS_SATURATION, INS_BITCRUSHER, NB_TYPES_INSERT };

struct Biquad {
    float b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
    float z1[2] = {0, 0}, z2[2] = {0, 0};
    float traiter(float x, int c) {
        float y = b0 * x + z1[c];
        z1[c] = b1 * x - a1 * y + z2[c];
        z2[c] = b2 * x - a2 * y;
        return y;
    }
    // Formules RBJ : 0 plateau grave, 1 cloche, 2 plateau aigu.
    void regler(int forme, float f, float gainDb, float q, float fs) {
        const float A = std::pow(10.f, gainDb / 40.f), w = 2.f * 3.14159265f * f / fs;
        const float cw = std::cos(w), sw = std::sin(w);
        float B0, B1, B2, A0, A1, A2;
        if (forme == 1) {
            const float al = sw / (2.f * q);
            B0 = 1 + al * A; B1 = -2 * cw; B2 = 1 - al * A; A0 = 1 + al / A; A1 = -2 * cw; A2 = 1 - al / A;
        } else {
            const float al = sw / 2.f * std::sqrt(2.f), r = 2.f * std::sqrt(A) * al;
            if (forme == 0) {
                B0 = A * ((A + 1) - (A - 1) * cw + r); B1 = 2 * A * ((A - 1) - (A + 1) * cw); B2 = A * ((A + 1) - (A - 1) * cw - r);
                A0 = (A + 1) + (A - 1) * cw + r; A1 = -2 * ((A - 1) + (A + 1) * cw); A2 = (A + 1) + (A - 1) * cw - r;
            } else {
                B0 = A * ((A + 1) + (A - 1) * cw + r); B1 = -2 * A * ((A - 1) + (A + 1) * cw); B2 = A * ((A + 1) + (A - 1) * cw - r);
                A0 = (A + 1) - (A - 1) * cw + r; A1 = 2 * ((A - 1) - (A + 1) * cw); A2 = (A + 1) - (A - 1) * cw - r;
            }
        }
        b0 = B0 / A0; b1 = B1 / A0; b2 = B2 / A0; a1 = A1 / A0; a2 = A2 / A0;
    }
};

struct EtatInsert {
    int type = -1;
    float s1[2] = {0, 0}, s2[2] = {0, 0}, lp[2] = {0, 0}, tenu[2] = {0, 0};
    float env = 0.f;
    int compteur = 0;
    Biquad eq[3];
    void remettre(int t) { *this = EtatInsert(); type = t; }
};

inline float dbVersGain(float db) { return std::pow(10.f, db / 20.f); }

inline void traiterInsert(EtatInsert& e, int type, const float* p, float* buf, int n, float fs) {
    if (e.type != type) e.remettre(type);
    switch (type) {
        case INS_FILTRE: {  // SVF : passe-bas, passe-bande ou passe-haut
            const float fc = std::min(20.f * std::pow(1000.f, p[0]), 0.45f * fs);
            const float g = std::tan(3.14159265f * fc / fs), k = 2.f - 1.9f * p[1];
            const float a1 = 1.f / (1.f + g * (g + k)), a2 = g * a1, a3 = g * a2;
            const int mode = p[2] < 0.34f ? 0 : (p[2] < 0.67f ? 1 : 2);
            for (int i = 0; i < n; ++i)
                for (int c = 0; c < 2; ++c) {
                    float x = buf[2 * i + c];
                    float v3 = x - e.s2[c], v1 = a1 * e.s1[c] + a2 * v3, v2 = e.s2[c] + a2 * e.s1[c] + a3 * v3;
                    e.s1[c] = 2.f * v1 - e.s1[c];
                    e.s2[c] = 2.f * v2 - e.s2[c];
                    float y = mode == 0 ? v2 : (mode == 1 ? v1 : x - k * v1 - v2);
                    buf[2 * i + c] = x + (y - x) * p[3];
                }
            break;
        }
        case INS_EQ: {  // ±12 dB à 200 Hz, 1 kHz, 5 kHz, puis gain de sortie ±12 dB
            e.eq[0].regler(0, 200.f, (p[0] - 0.5f) * 24.f, 0.7f, fs);
            e.eq[1].regler(1, 1000.f, (p[1] - 0.5f) * 24.f, 0.9f, fs);
            e.eq[2].regler(2, 5000.f, (p[2] - 0.5f) * 24.f, 0.7f, fs);
            const float g = dbVersGain((p[3] - 0.5f) * 24.f);
            for (int i = 0; i < n; ++i)
                for (int c = 0; c < 2; ++c) {
                    float x = buf[2 * i + c];
                    for (auto& b : e.eq) x = b.traiter(x, c);
                    buf[2 * i + c] = x * g;
                }
            break;
        }
        case INS_COMPRESSEUR: {  // seuil -40..0 dB, ratio 1..20, relâche 20..1000 ms, gain 0..24 dB ; attaque 3 ms
            const float seuil = -40.f + 40.f * p[0], ratio = 1.f + 19.f * p[1] * p[1];
            const float att = std::exp(-1.f / (0.003f * fs)), rel = std::exp(-1.f / ((0.02f + 0.98f * p[2]) * fs));
            const float gain = 24.f * p[3];
            for (int i = 0; i < n; ++i) {
                const float x = std::max(std::fabs(buf[2 * i]), std::fabs(buf[2 * i + 1]));
                e.env = x > e.env ? att * e.env + (1 - att) * x : rel * e.env + (1 - rel) * x;
                const float depasse = 20.f * std::log10(e.env + 1e-9f) - seuil;
                const float g = dbVersGain((depasse > 0.f ? -depasse * (1.f - 1.f / ratio) : 0.f) + gain);
                buf[2 * i] *= g;
                buf[2 * i + 1] *= g;
            }
            break;
        }
        case INS_SATURATION: {  // drive 0..36 dB, tonalité (passe-bas 1..20 kHz), mélange, sortie -18..+6 dB
            const float d = dbVersGain(36.f * p[0]);
            const float fc = 1000.f * std::pow(20.f, p[1]), a = 1.f - std::exp(-2.f * 3.14159265f * fc / fs);
            const float sortie = dbVersGain(-18.f + 24.f * p[3]);
            for (int i = 0; i < n; ++i)
                for (int c = 0; c < 2; ++c) {
                    const float x = buf[2 * i + c];
                    const float y = std::tanh(x * d) / std::sqrt(d);
                    e.lp[c] += a * (y - e.lp[c]);
                    buf[2 * i + c] = (x + (e.lp[c] - x) * p[2]) * sortie;
                }
            break;
        }
        case INS_BITCRUSHER: {  // bits 16..2, réduction 1..32, mélange, sortie -18..+6 dB
            const float bits = 16.f - 14.f * p[0], q = std::pow(2.f, bits - 1.f);
            const int pas = 1 + (int)(31.f * p[1] * p[1]);
            const float sortie = dbVersGain(-18.f + 24.f * p[3]);
            for (int i = 0; i < n; ++i) {
                if (e.compteur++ % pas == 0)
                    for (int c = 0; c < 2; ++c) e.tenu[c] = std::round(buf[2 * i + c] * q) / q;
                for (int c = 0; c < 2; ++c) {
                    const float x = buf[2 * i + c];
                    buf[2 * i + c] = (x + (e.tenu[c] - x) * p[2]) * sortie;
                }
            }
            break;
        }
        default:
            break;
    }
}

}  // namespace pm
