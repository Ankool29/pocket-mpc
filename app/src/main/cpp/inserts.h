// Effets d'insert des tracks : filtre, EQ, compresseur, saturation, bitcrusher, chorus, flanger, phaser,
// délais, réverbe plaque avec shimmer, transitoires, stéréo, trémolo, sidechain, granulaire (Clouds).
// Tout se calcule dans le fil audio, sans allocation. Les 4 paramètres sont normalisés entre 0 et 1.
#pragma once
#include <algorithm>
#include <cmath>
#include "airwindows_ins.h"
#include "clouds_ins.h"

namespace pm {

enum TypeInsert { INS_AUCUN = 0, INS_FILTRE, INS_EQ, INS_COMPRESSEUR, INS_SATURATION, INS_BITCRUSHER,
                  INS_CHORUS, INS_FLANGER, INS_PHASER, INS_DELAI, INS_BANDE, INS_PLAQUE, INS_TRANSITOIRES, INS_STEREO,
                  INS_TREMOLO, INS_SIDECHAIN, INS_GRANULAIRE,
                  INS_AW,  // premier des dix effets Airwindows (ordre de AwIns::desc)
                  NB_TYPES_INSERT = INS_AW + NB_AW };
constexpr int NB_PARAMS_INSERT = 6;
constexpr int TAILLE_LIGNE = 2 * 96000;  // mémoire d'un insert à retard (2 s stéréo à 48 kHz)
constexpr float PI_F = 3.14159265f;
// Divisions du tempo (en temps) : 1/32, 1/16T, 1/16, 1/8T, 1/16., 1/8, 1/4T, 1/8., 1/4, 1/2T, 1/4., 1/2, 1 mesure
constexpr int NB_DIVS = 13;
constexpr float DIVS_DELAI[NB_DIVS] = {0.125f, 1.f / 6, 0.25f, 1.f / 3, 0.375f, 0.5f, 2.f / 3, 0.75f, 1.f, 4.f / 3, 1.5f, 2.f, 4.f};
inline bool insertAMemoire(int t) { return t >= INS_CHORUS && t <= INS_PLAQUE && t != INS_PHASER; }

/** Ce que le moteur prête à un insert : mémoire de retard, granulaire, signaux des tracks (sidechain), tempo. */
struct CtxInsert {
    float* ligne = nullptr;
    int taille = 0;
    CloudsIns* clouds = nullptr;
    AwIns* aw = nullptr;
    const float* const* cles = nullptr;
    int piste = 0;
    float bpm = 120.f;
};

/** Lecture interpolée d'une ligne stéréo de [L] images, [d] images en arrière de [pos]. */
inline float lireStereo(const float* l, int L, int pos, float d, int c) {
    const float x = (float)pos - d;
    const int a = (int)std::floor(x);
    const float f = x - a;
    const int i0 = ((a % L) + L) % L, i1 = (i0 + 1) % L;
    return l[2 * i0 + c] + (l[2 * i1 + c] - l[2 * i0 + c]) * f;
}

/** Réverbe plaque (Dattorro) : 14 lignes mono rangées dans la mémoire de l'insert. */
struct Plaque {
    static constexpr int FEN = 4096;
    static constexpr int BASE[14] = {9601, 142, 107, 379, 277, 704, 4453, 1800, 3720, 940, 4217, 2656, 3163, 0};
    float* m;
    int off[14], len[14];
    float r;
    bool ok = true;
    Plaque(float fs, float* mem, int taille) : m(mem), r(fs / 29761.f) {
        int o = 0;
        for (int k = 0; k < 14; ++k) {
            len[k] = k == 0 ? (int)(0.2f * fs) + 2 : (k == 13 ? FEN + 2 : (int)(BASE[k] * r) + 2);
            off[k] = o;
            o += len[k];
        }
        ok = o <= taille;
    }
    float longueur(int k) const { return (float)(len[k] - 2); }
    void ecrire(int k, int t, float v) { m[off[k] + t % len[k]] = v; }
    float lire(int k, int t, float d) const {
        const float x = (float)t - d;
        const int a = (int)std::floor(x);
        const float f = x - a;
        const int i0 = ((a % len[k]) + len[k]) % len[k], i1 = (i0 + 1) % len[k];
        return m[off[k] + i0] + (m[off[k] + i1] - m[off[k] + i0]) * f;
    }
    float tap(int k, int t, int d) const { return lire(k, t, std::min((float)(d * r), longueur(k))); }
    float passeTout(int k, int t, float x, float g, float mod = 0.f) {
        const bool module = k == 5 || k == 9;  // passe-tout modulés de la cuve
        const float retard = lire(k, t, module ? longueur(k) - 16.f * r + mod : longueur(k));
        const float w = x - g * retard;
        ecrire(k, t, w);
        return retard + g * w;
    }
};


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
    float env = 0.f, env2 = 0.f, lisse = 0.f;
    float phase[2] = {0, 0}, fbs[2] = {0, 0}, ap[2][6] = {};
    int compteur = 0, pos = 0;
    Biquad eq[3];
    void remettre(int t) { *this = EtatInsert(); type = t; }
};

inline float dbVersGain(float db) { return std::pow(10.f, db / 20.f); }

inline void traiterInsert(EtatInsert& e, int type, const float* p, float* buf, int n, float fs, const CtxInsert& ctx) {
    if (e.type != type) {
        e.remettre(type);
        if (ctx.ligne && insertAMemoire(type)) std::fill(ctx.ligne, ctx.ligne + ctx.taille, 0.f);
        if (ctx.clouds && type == INS_GRANULAIRE) ctx.clouds->init();
    }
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
        case INS_CHORUS:    // vitesse 0,05..5 Hz, profondeur, largeur stéréo, mélange
        case INS_FLANGER: { // vitesse, profondeur, retour, mélange
            if (!ctx.ligne) break;
            const int L = ctx.taille / 2;
            const bool ch = type == INS_CHORUS;
            const float hz = 0.05f * std::pow(100.f, p[0]);
            const float base = (ch ? 0.012f : 0.0003f) * fs, prof = (ch ? 0.008f : 0.006f) * fs * p[1];
            const float decal = ch ? 0.5f * p[2] : 0.25f, retour = ch ? 0.f : 0.95f * p[2], mel = p[3];
            for (int i = 0; i < n; ++i) {
                e.phase[0] += hz / fs;
                if (e.phase[0] >= 1.f) e.phase[0] -= 1.f;
                for (int c = 0; c < 2; ++c) {
                    const float ph = e.phase[0] + (c ? decal : 0.f);
                    const float d = base + prof * (0.5f + 0.5f * std::sin(2.f * PI_F * ph));
                    const float w = lireStereo(ctx.ligne, L, e.pos, d, c);
                    const float x = buf[2 * i + c];
                    ctx.ligne[2 * (e.pos % L) + c] = x + retour * w;
                    buf[2 * i + c] = x * (1.f - 0.5f * mel) + w * 0.5f * mel * (ch ? 1.4f : 1.f);
                }
                ++e.pos;
            }
            break;
        }
        case INS_PHASER: {  // vitesse, profondeur, retour, mélange ; 6 étages passe-tout
            const float hz = 0.03f * std::pow(150.f, p[0]);
            for (int i = 0; i < n; ++i) {
                e.phase[0] += hz / fs;
                if (e.phase[0] >= 1.f) e.phase[0] -= 1.f;
                for (int c = 0; c < 2; ++c) {
                    const float l = 0.5f + 0.5f * std::sin(2.f * PI_F * (e.phase[0] + 0.25f * c));
                    const float f = 200.f * std::pow(1.f + 14.f * p[1], l);
                    const float t = std::tan(PI_F * std::min(f, 0.45f * fs) / fs), a = (t - 1.f) / (t + 1.f);
                    const float x = buf[2 * i + c];
                    float y = x + 0.9f * p[2] * e.fbs[c];
                    for (int k = 0; k < 6; ++k) {
                        const float o = a * y + e.ap[c][k];
                        e.ap[c][k] = y - a * o;
                        y = o;
                    }
                    e.fbs[c] = y;
                    buf[2 * i + c] = x * (1.f - 0.5f * p[3]) + y * 0.5f * p[3] * 1.4f;
                }
            }
            break;
        }
        case INS_DELAI:    // temps (divisions du tempo), retour, tonalité, ping-pong, mélange
        case INS_BANDE: {  // temps 30..1200 ms, retour, usure, saturation, tonalité, mélange
            if (!ctx.ligne) break;
            const int L = ctx.taille / 2;
            const bool bande = type == INS_BANDE;
            float cible;
            if (bande) cible = 0.03f * std::pow(40.f, p[0]) * fs;
            else cible = DIVS_DELAI[std::clamp((int)(p[0] * (NB_DIVS - 1) + 0.5f), 0, NB_DIVS - 1)] * 60.f / ctx.bpm * fs;
            cible = std::clamp(cible, 2.f, (float)(L - 8));
            if (e.lisse <= 0.f) e.lisse = cible;
            const float retour = 0.98f * p[1];
            const float ton = bande ? p[4] : p[2];
            const float fc = 500.f * std::pow(36.f, ton), a = 1.f - std::exp(-2.f * PI_F * std::min(fc, 0.45f * fs) / fs);
            const float pp = bande ? 0.f : p[3], mel = bande ? p[5] : p[4];
            const float usure = bande ? p[2] : 0.f, drive = bande ? 1.f + 6.f * p[3] : 1.f;
            for (int i = 0; i < n; ++i) {
                e.lisse += (cible - e.lisse) * (bande ? 0.00005f : 0.0005f);  // la bande glisse, le numérique suit vite
                float d = e.lisse;
                if (bande) {
                    e.phase[0] += 0.6f / fs; if (e.phase[0] >= 1.f) e.phase[0] -= 1.f;
                    e.phase[1] += 6.5f / fs; if (e.phase[1] >= 1.f) e.phase[1] -= 1.f;
                    d += usure * fs * (0.002f * std::sin(2.f * PI_F * e.phase[0]) + 0.0003f * std::sin(2.f * PI_F * e.phase[1]));
                }
                const float wl = lireStereo(ctx.ligne, L, e.pos, d, 0), wr = lireStereo(ctx.ligne, L, e.pos, d, 1);
                float fl = wl * (1.f - pp) + wr * pp, fr = wr * (1.f - pp) + wl * pp;
                e.lp[0] += a * (fl - e.lp[0]);
                e.lp[1] += a * (fr - e.lp[1]);
                fl = e.lp[0]; fr = e.lp[1];
                if (bande) { fl = std::tanh(fl * drive) / drive; fr = std::tanh(fr * drive) / drive; }
                const float xl = buf[2 * i], xr = buf[2 * i + 1];
                const float inL = xl * (1.f - pp) + 0.5f * (xl + xr) * pp, inR = xr * (1.f - pp);  // ping-pong : on entre par la gauche
                ctx.ligne[2 * (e.pos % L)] = inL + retour * fl;
                ctx.ligne[2 * (e.pos % L) + 1] = inR + retour * fr;
                ++e.pos;
                buf[2 * i] = xl * (1.f - 0.5f * mel) + wl * mel;
                buf[2 * i + 1] = xr * (1.f - 0.5f * mel) + wr * mel;
            }
            break;
        }
        case INS_PLAQUE: {  // taille, amorti, pré-délai, shimmer, modulation, mélange
            if (!ctx.ligne) break;
            Plaque pl(fs, ctx.ligne, ctx.taille);
            if (!pl.ok) break;
            const float decay = 0.3f + 0.68f * p[0], amorti = 0.05f + 0.85f * p[1];
            const float pre = 0.2f * p[2] * fs, shim = 0.6f * p[3], modu = p[4] * 12.f * pl.r, mel = p[5];
            for (int i = 0; i < n; ++i) {
                const int t = e.pos++;
                const float x = 0.5f * (buf[2 * i] + buf[2 * i + 1]);
                pl.ecrire(0, t, x);
                float v = pl.lire(0, t, std::max(1.f, pre));
                e.lp[0] += 0.7f * (v - e.lp[0]);
                v = e.lp[0];
                v = pl.passeTout(1, t, v, 0.75f); v = pl.passeTout(2, t, v, 0.75f);
                v = pl.passeTout(3, t, v, 0.625f); v = pl.passeTout(4, t, v, 0.625f);
                // shimmer : une octave au-dessus, réinjectée dans la cuve
                e.phase[1] += 1.f / Plaque::FEN; if (e.phase[1] >= 1.f) e.phase[1] -= 1.f;
                const float h2 = e.phase[1] + 0.5f >= 1.f ? e.phase[1] - 0.5f : e.phase[1] + 0.5f;
                const float ps = (1.f - std::fabs(2.f * e.phase[1] - 1.f)) * pl.lire(13, t, Plaque::FEN * (1.f - e.phase[1]) + 1.f)
                               + (1.f - std::fabs(2.f * h2 - 1.f)) * pl.lire(13, t, Plaque::FEN * (1.f - h2) + 1.f);
                v += shim * ps;
                e.phase[0] += 0.8f / fs; if (e.phase[0] >= 1.f) e.phase[0] -= 1.f;
                const float m = modu * std::sin(2.f * PI_F * e.phase[0]), m2 = modu * std::cos(2.f * PI_F * e.phase[0]);
                const float finD = pl.lire(12, t, pl.longueur(12) - 1.f), finG = pl.lire(8, t, pl.longueur(8) - 1.f);
                // côté gauche
                float g = pl.passeTout(5, t, v + decay * finD, -0.7f, m);
                pl.ecrire(6, t, g);
                g = pl.lire(6, t, pl.longueur(6) - 1.f);
                e.lp[1] += (1.f - amorti) * (g - e.lp[1]);
                g = pl.passeTout(7, t, e.lp[1] * decay, 0.5f);
                pl.ecrire(8, t, g);
                // côté droit
                float d = pl.passeTout(9, t, v + decay * finG, -0.7f, m2);
                pl.ecrire(10, t, d);
                d = pl.lire(10, t, pl.longueur(10) - 1.f);
                e.s1[0] += (1.f - amorti) * (d - e.s1[0]);
                d = pl.passeTout(11, t, e.s1[0] * decay, 0.5f);
                pl.ecrire(12, t, d);
                const float yl = 0.6f * (pl.tap(10, t, 266) + pl.tap(10, t, 2974) - pl.tap(11, t, 1913) + pl.tap(12, t, 1996) - pl.tap(6, t, 1990) - pl.tap(7, t, 187) - pl.tap(8, t, 1066));
                const float yr = 0.6f * (pl.tap(6, t, 353) + pl.tap(6, t, 3627) - pl.tap(7, t, 1228) + pl.tap(8, t, 2673) - pl.tap(10, t, 2111) - pl.tap(11, t, 335) - pl.tap(12, t, 121));
                pl.ecrire(13, t, 0.5f * (yl + yr));
                buf[2 * i] = buf[2 * i] * (1.f - 0.5f * mel) + yl * mel;
                buf[2 * i + 1] = buf[2 * i + 1] * (1.f - 0.5f * mel) + yr * mel;
            }
            break;
        }
        case INS_TRANSITOIRES: {  // attaque -/+, maintien -/+, sortie
            const float af = std::exp(-1.f / (0.001f * fs)), rf = std::exp(-1.f / (0.02f * fs));
            const float as = std::exp(-1.f / (0.02f * fs)), rs = std::exp(-1.f / (0.3f * fs));
            const float att = (p[0] - 0.5f) * 3.f, mai = (p[1] - 0.5f) * 3.f, sortie = dbVersGain(-12.f + 24.f * p[2]);
            for (int i = 0; i < n; ++i) {
                const float x = std::max(std::fabs(buf[2 * i]), std::fabs(buf[2 * i + 1]));
                e.env = x > e.env ? af * e.env + (1 - af) * x : rf * e.env + (1 - rf) * x;
                e.env2 = x > e.env2 ? as * e.env2 + (1 - as) * x : rs * e.env2 + (1 - rs) * x;
                const float r = (e.env + 1e-5f) / (e.env2 + 1e-5f);
                const float g = std::clamp(r > 1.f ? std::pow(r, att) : std::pow(1.f / r, mai), 0.05f, 8.f) * sortie;
                buf[2 * i] *= g;
                buf[2 * i + 1] *= g;
            }
            break;
        }
        case INS_STEREO: {  // largeur 0..200 %, graves en mono (arrêt, 40..400 Hz), sortie
            const float larg = 2.f * p[0];
            const float fc = 40.f * std::pow(10.f, p[1]), a = 1.f - std::exp(-2.f * PI_F * fc / fs);
            const float sortie = dbVersGain(-12.f + 24.f * p[2]);
            for (int i = 0; i < n; ++i) {
                const float m = 0.5f * (buf[2 * i] + buf[2 * i + 1]);
                float s = 0.5f * (buf[2 * i] - buf[2 * i + 1]);
                e.lp[0] += a * (s - e.lp[0]);
                if (p[1] > 0.02f) s -= e.lp[0];
                s *= larg;
                buf[2 * i] = (m + s) * sortie;
                buf[2 * i + 1] = (m - s) * sortie;
            }
            break;
        }
        case INS_TREMOLO: {  // vitesse (divisions du tempo), profondeur, forme (sinus → carré), mode (trémolo / balance)
            const float temps = DIVS_DELAI[std::clamp((int)(p[0] * (NB_DIVS - 1) + 0.5f), 0, NB_DIVS - 1)];
            const float hz = ctx.bpm / 60.f / temps, dur = 1.f + 20.f * p[2];
            const bool pan = p[3] >= 0.5f;
            for (int i = 0; i < n; ++i) {
                e.phase[0] += hz / fs;
                if (e.phase[0] >= 1.f) e.phase[0] -= 1.f;
                const float o = std::tanh(dur * std::sin(2.f * PI_F * e.phase[0])) / std::tanh(dur);  // -1..1
                if (pan) {
                    const float b = o * p[1];
                    buf[2 * i] *= std::min(1.f, 1.f - b);
                    buf[2 * i + 1] *= std::min(1.f, 1.f + b);
                } else {
                    const float g = 1.f - p[1] * (0.5f - 0.5f * o);
                    buf[2 * i] *= g;
                    buf[2 * i + 1] *= g;
                }
            }
            break;
        }
        case INS_SIDECHAIN: {  // source (track), seuil -50..0 dB, profondeur, relâche 30..800 ms ; attaque 1 ms
            const int src = std::clamp((int)(p[0] * 7.f + 0.5f), 0, 7);
            if (!ctx.cles || src == ctx.piste) break;
            const float* cle = ctx.cles[src];
            const float att = std::exp(-1.f / (0.001f * fs)), rel = std::exp(-1.f / ((0.03f + 0.77f * p[3]) * fs));
            const float seuil = -50.f + 50.f * p[1];
            for (int i = 0; i < n; ++i) {
                const float x = cle[i];
                e.env = x > e.env ? att * e.env + (1 - att) * x : rel * e.env + (1 - rel) * x;
                const float depasse = std::clamp((20.f * std::log10(e.env + 1e-9f) - seuil) / 12.f, 0.f, 1.f);
                const float g = 1.f - p[2] * depasse;
                buf[2 * i] *= g;
                buf[2 * i + 1] *= g;
            }
            break;
        }
        case INS_GRANULAIRE:
            if (ctx.clouds) ctx.clouds->traiter(p, buf, n);
            break;
        default:
            if (type >= INS_AW && ctx.aw && ctx.aw->index == type - INS_AW) ctx.aw->traiter(p, buf, n, fs);
            break;
    }
}

}  // namespace pm
