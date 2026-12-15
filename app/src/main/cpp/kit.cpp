// Kit d'usine synthétisé : l'app fait du son dès le premier lancement, sans fichier.
#include <cmath>
#include <functional>

#include "moteur.h"

namespace pm {

namespace {
constexpr float FS = 48000.f;
constexpr float DEUX_PI = 6.28318531f;

uint32_t graine = 12345;
float bruit() {
    graine = graine * 1664525u + 1013904223u;
    return (float)((graine >> 8) & 0xFFFF) / 32768.f - 1.f;
}
float carre(float phase) { return std::sin(phase) >= 0.f ? 1.f : -1.f; }

std::shared_ptr<Echantillon> fabriquer(float duree, const std::function<float(float)>& f) {
    auto e = std::make_shared<Echantillon>();
    int64_t n = (int64_t)(duree * FS);
    std::vector<float> m(n);
    float crete = 0.f;
    for (int64_t i = 0; i < n; ++i) {
        m[i] = f((float)i / FS);
        crete = std::max(crete, std::fabs(m[i]));
    }
    float g = crete > 0.f ? 0.9f / crete : 1.f;
    int64_t fondu = (int64_t)(0.005f * FS);
    e->donnees.resize(2 * n);
    for (int64_t i = 0; i < n; ++i) {
        float s = m[i] * g;
        if (n - i < fondu) s *= (float)(n - i) / (float)fondu;
        e->donnees[2 * i] = s;
        e->donnees[2 * i + 1] = s;
    }
    e->images = n;
    e->frequence = FS;
    return e;
}

// Bruit filtré passe-haut (différence première)
struct BruitAigu {
    float precedent = 0.f;
    float operator()() { float b = bruit(); float s = b - precedent; precedent = b; return s * 0.5f; }
};
}  // namespace

std::shared_ptr<Echantillon> sonClic(bool fort) {
    float f = fort ? 1600.f : 1000.f;
    return fabriquer(0.03f, [f](float t) { return std::sin(DEUX_PI * f * t) * std::exp(-t * 150.f); });
}

std::shared_ptr<Echantillon> sonKit(int indice) {
    float phase = 0.f, phase2 = 0.f;
    BruitAigu aigu;
    switch (indice) {
        case 0:  // grosse caisse
            return fabriquer(0.6f, [&](float t) {
                float f = 45.f + 110.f * std::exp(-t * 30.f);
                phase += DEUX_PI * f / FS;
                return std::sin(phase) * std::exp(-t * 6.f) + bruit() * std::exp(-t * 400.f) * 0.3f;
            });
        case 1:  // caisse claire
            return fabriquer(0.35f, [&](float t) {
                return 0.6f * bruit() * std::exp(-t * 18.f) + 0.5f * std::sin(DEUX_PI * 180.f * t) * std::exp(-t * 25.f);
            });
        case 2:  // charley fermé
            return fabriquer(0.12f, [&](float t) { return aigu() * std::exp(-t * 60.f); });
        case 3:  // charley ouvert
            return fabriquer(0.6f, [&](float t) { return aigu() * std::exp(-t * 7.f); });
        case 4:  // clap
            return fabriquer(0.4f, [&](float t) {
                float env = 0.f;
                for (float k : {0.f, 0.011f, 0.022f})
                    if (t >= k) env += std::exp(-(t - k) * 200.f);
                if (t >= 0.03f) env += 0.5f * std::exp(-(t - 0.03f) * 12.f);
                return aigu() * env;
            });
        case 5: case 6: case 7: {  // toms
            float base = indice == 5 ? 90.f : indice == 6 ? 130.f : 180.f;
            return fabriquer(0.5f, [&](float t) {
                phase += DEUX_PI * base * (1.f + 0.5f * std::exp(-t * 20.f)) / FS;
                return std::sin(phase) * std::exp(-t * 8.f);
            });
        }
        case 8:  // rimshot
            return fabriquer(0.08f, [&](float t) {
                return std::sin(DEUX_PI * 1700.f * t) * std::exp(-t * 90.f) + 0.4f * bruit() * std::exp(-t * 150.f);
            });
        case 9:  // cloche
            return fabriquer(0.4f, [&](float t) {
                return 0.5f * (carre(DEUX_PI * 540.f * t) + carre(DEUX_PI * 800.f * t)) * std::exp(-t * 9.f);
            });
        case 10:  // cymbale
            return fabriquer(1.5f, [&](float t) {
                return aigu() * (0.6f + 0.4f * carre(DEUX_PI * 3100.f * t)) * std::exp(-t * 3.f);
            });
        case 11:  // shaker
            return fabriquer(0.2f, [&](float t) {
                return aigu() * std::min(1.f, t / 0.03f) * std::exp(-t * 25.f);
            });
        case 12:  // basse 808
            return fabriquer(1.5f, [&](float t) {
                phase += DEUX_PI * 55.f * (1.f + 0.8f * std::exp(-t * 40.f)) / FS;
                return std::tanh(2.f * std::sin(phase)) * std::exp(-t * 1.8f);
            });
        case 13:  // bip
            return fabriquer(0.25f, [&](float t) { return std::sin(DEUX_PI * 1000.f * t) * std::exp(-t * 15.f); });
        case 14:  // accord (do majeur)
            return fabriquer(1.f, [&](float t) {
                float s = 0.f;
                for (float f : {261.63f, 329.63f, 392.f, 523.25f}) s += std::sin(DEUX_PI * f * t);
                return s * std::exp(-t * 3.f) * std::min(1.f, t / 0.005f);
            });
        default:  // zap
            return fabriquer(0.25f, [&](float t) {
                phase2 += DEUX_PI * (80.f + 2000.f * std::exp(-t * 25.f)) / FS;
                return carre(phase2) * std::exp(-t * 12.f) * 0.6f;
            });
    }
}

}  // namespace pm
