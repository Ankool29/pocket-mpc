// Granulaire en insert : le processeur de Clouds (Mutable Instruments, licence MIT).
// Alloué par le fil d'interface (reglerInsert), jamais par le fil audio.
#pragma once
#include <algorithm>
#include <cstdint>
#include "clouds/dsp/granular_processor.h"

namespace pm {

struct CloudsIns {
    clouds::GranularProcessor proc;
    uint8_t grand[118784];
    uint8_t petit[65536 - 128];
    clouds::ShortFrame entree[32], sortie[32];

    void init() {
        proc.Init(grand, sizeof grand, petit, sizeof petit);
        proc.set_playback_mode(clouds::PLAYBACK_MODE_GRANULAR);
        proc.set_quality(0);
        proc.Prepare();
    }

    // p : position, taille, hauteur (±24 demi-tons), densité, texture, mélange
    void traiter(const float* p, float* buf, int n) {
        clouds::Parameters* q = proc.mutable_parameters();
        q->position = p[0];
        q->size = p[1];
        q->pitch = (p[2] - 0.5f) * 48.f;
        q->density = p[3];
        q->texture = p[4];
        q->dry_wet = p[5];
        q->stereo_spread = 0.5f;
        q->feedback = 0.1f;
        q->reverb = 0.2f;
        q->freeze = false;
        q->trigger = false;
        q->gate = false;
        for (int fait = 0; fait < n; fait += 32) {
            const int k = std::min(32, n - fait);
            for (int i = 0; i < k; ++i) {
                entree[i].l = (short)std::clamp(buf[2 * (fait + i)] * 32767.f, -32767.f, 32767.f);
                entree[i].r = (short)std::clamp(buf[2 * (fait + i) + 1] * 32767.f, -32767.f, 32767.f);
            }
            proc.Prepare();
            proc.Process(entree, sortie, k);
            for (int i = 0; i < k; ++i) {
                buf[2 * (fait + i)] = sortie[i].l / 32768.f;
                buf[2 * (fait + i) + 1] = sortie[i].r / 32768.f;
            }
        }
    }
};

}  // namespace pm
