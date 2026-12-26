// Dix effets Airwindows (Chris Johnson, licence MIT) utilisés comme inserts.
// Créés par le fil d'interface (ils allouent), utilisés par le fil audio (ils n'allouent plus).
#pragma once
#include <algorithm>
#include <memory>
#include "tiers/airwindows/audioeffectx.h"

AudioEffectX* creer_Galactic();
AudioEffectX* creer_Chamber();
AudioEffectX* creer_MatrixVerb();
AudioEffectX* creer_Infinity();
AudioEffectX* creer_ToTape6();
AudioEffectX* creer_IronOxide5();
AudioEffectX* creer_Mackity();
AudioEffectX* creer_Density();
AudioEffectX* creer_Pressure4();
AudioEffectX* creer_ADClip7();

namespace pm {

constexpr int NB_AW = 10;

struct AwIns {
    struct Desc { AudioEffectX* (*creer)(); int nb; int params[6]; };
    static const Desc& desc(int i) {
        static const Desc D[NB_AW] = {
            {creer_Galactic, 5, {0, 1, 2, 3, 4}}, {creer_Chamber, 5, {0, 1, 2, 3, 4}},
            {creer_MatrixVerb, 6, {0, 1, 4, 5, 3, 6}}, {creer_Infinity, 4, {0, 1, 2, 3}},
            {creer_ToTape6, 6, {0, 1, 2, 3, 4, 5}}, {creer_IronOxide5, 6, {0, 1, 2, 3, 5, 6}},
            {creer_Mackity, 2, {0, 1}}, {creer_Density, 4, {0, 1, 2, 3}},
            {creer_Pressure4, 4, {0, 1, 2, 3}}, {creer_ADClip7, 4, {0, 1, 2, 3}},
        };
        return D[i];
    }
    const int index;
    std::unique_ptr<AudioEffectX> fx;

    explicit AwIns(int i) : index(i), fx(desc(i).creer()) {
        if (i == 2) fx->setParameter(2, 0.3f);  // vitesse du vibrato, fixe
        if (i == 5) fx->setParameter(4, 0.f);   // pas de souffle de bande
    }

    void traiter(const float* p, float* buf, int n, float fs) {
        fx->setSampleRate(fs);
        const Desc& d = desc(index);
        for (int k = 0; k < d.nb; ++k) {
            float v = p[k];
            if (index == 5 && k == 5) v = 0.5f + 0.5f * v;  // mélange : 0,5 = son direct, 1 = bande
            if (index == 1 && (k == 2 || k == 3)) v *= 0.7f;  // clarté et noirceur à fond ensemble couperaient tout le son
            fx->setParameter(d.params[k], v);
        }
        float g[256], r[256];
        float* c[2] = {g, r};
        for (int fait = 0; fait < n; fait += 256) {
            const int m = std::min(256, n - fait);
            for (int i = 0; i < m; ++i) { g[i] = buf[2 * (fait + i)]; r[i] = buf[2 * (fait + i) + 1]; }
            fx->processReplacing(c, c, m);
            for (int i = 0; i < m; ++i) { buf[2 * (fait + i)] = g[i]; buf[2 * (fait + i) + 1] = r[i]; }
        }
    }
};

}  // namespace pm
