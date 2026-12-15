// Sortie audio Oboe (faible latence) et pont JNI vers com.ankool29.pocketmpc.audio.Moteur
#include <jni.h>
#include <oboe/Oboe.h>

#include <algorithm>
#include <cmath>
#include <mutex>
#include <vector>

#include "moteur.h"

using namespace pm;

namespace {
Moteur gMoteur;

class Sortie : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool ouvrir() {
        std::lock_guard<std::mutex> l(verrou);
        if (flux) return true;
        oboe::AudioStreamBuilder b;
        b.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setSharingMode(oboe::SharingMode::Exclusive)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(oboe::ChannelCount::Stereo)
            ->setFormatConversionAllowed(true)
            ->setChannelConversionAllowed(true)
            ->setDataCallback(this)
            ->setErrorCallback(this);
        std::shared_ptr<oboe::AudioStream> s;
        if (b.openStream(s) != oboe::Result::OK) return false;
        s->setBufferSizeInFrames(s->getFramesPerBurst() * 2);
        if (s->requestStart() != oboe::Result::OK) {
            s->close();
            return false;
        }
        flux = s;
        return true;
    }

    void fermer() {
        std::lock_guard<std::mutex> l(verrou);
        if (flux) {
            flux->stop();
            flux->close();
            flux.reset();
        }
    }

    float latence() {
        std::lock_guard<std::mutex> l(verrou);
        if (!flux) return -1.f;
        auto r = flux->calculateLatencyMillis();
        return r ? (float)r.value() : -1.f;
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* s, void* donnees, int32_t n) override {
        gMoteur.rendre(static_cast<float*>(donnees), n, (float)s->getSampleRate());
        return oboe::DataCallbackResult::Continue;
    }

    // Casque branché/débranché : on rouvre le flux sur la nouvelle sortie.
    void onErrorAfterClose(oboe::AudioStream*, oboe::Result r) override {
        if (r != oboe::Result::ErrorDisconnected) return;
        {
            std::lock_guard<std::mutex> l(verrou);
            flux.reset();
        }
        ouvrir();
    }

private:
    std::mutex verrou;
    std::shared_ptr<oboe::AudioStream> flux;
};

Sortie gSortie;

jfloatArray versJava(JNIEnv* env, const std::vector<float>& v) {
    jfloatArray t = env->NewFloatArray((jsize)v.size());
    env->SetFloatArrayRegion(t, 0, (jsize)v.size(), v.data());
    return t;
}
}  // namespace

#define FN(nom) Java_com_ankool29_pocketmpc_audio_Moteur_##nom

extern "C" {

JNIEXPORT jboolean JNICALL FN(demarrer)(JNIEnv*, jobject) { return gSortie.ouvrir(); }
JNIEXPORT void JNICALL FN(arreter)(JNIEnv*, jobject) { gSortie.fermer(); }
JNIEXPORT jfloat JNICALL FN(latenceMs)(JNIEnv*, jobject) { return gSortie.latence(); }

JNIEXPORT void JNICALL FN(jouer)(JNIEnv*, jobject, jint pad, jfloat vel) { gMoteur.jouer(pad, vel); }
JNIEXPORT void JNICALL FN(jouerTranche)(JNIEnv*, jobject, jint pad, jfloat vel, jfloat debut, jfloat fin) {
    gMoteur.jouer(pad, vel, debut, fin);
}
JNIEXPORT void JNICALL FN(relacher)(JNIEnv*, jobject, jint pad) { gMoteur.relacher(pad); }
JNIEXPORT void JNICALL FN(toutCouper)(JNIEnv*, jobject) { gMoteur.toutCouper(); }

JNIEXPORT void JNICALL FN(charger)(JNIEnv* env, jobject, jint pad, jfloatArray donnees, jfloat freq) {
    auto e = std::make_shared<Echantillon>();
    jsize n = env->GetArrayLength(donnees);
    e->donnees.resize(n);
    env->GetFloatArrayRegion(donnees, 0, n, e->donnees.data());
    e->images = n / 2;
    e->frequence = freq;
    gMoteur.definir(pad, e);
}
JNIEXPORT void JNICALL FN(chargerSonKit)(JNIEnv*, jobject, jint pad, jint indice) { gMoteur.definir(pad, sonKit(indice)); }
JNIEXPORT void JNICALL FN(copier)(JNIEnv*, jobject, jint src, jint dst, jfloat debut, jfloat fin) {
    gMoteur.copier(src, dst, debut, fin);
}
JNIEXPORT void JNICALL FN(vider)(JNIEnv*, jobject, jint pad) { gMoteur.definir(pad, nullptr); }
JNIEXPORT void JNICALL FN(regler)(JNIEnv*, jobject, jint pad, jint p, jfloat v) { gMoteur.regler(pad, p, v); }
JNIEXPORT jfloat JNICALL FN(lire)(JNIEnv*, jobject, jint pad, jint p) { return gMoteur.lire(pad, p); }

JNIEXPORT jfloat JNICALL FN(duree)(JNIEnv*, jobject, jint pad) {
    auto e = gMoteur.echantillon(pad);
    return (e && e->frequence > 0.f) ? (float)e->images / e->frequence : 0.f;
}

// n paires (min, max) sur tout le son, normalisées pour l'affichage
JNIEXPORT jfloatArray JNICALL FN(apercu)(JNIEnv* env, jobject, jint pad, jint n) {
    n = std::max(n, 0);
    std::vector<float> r(2 * n, 0.f);
    auto e = gMoteur.echantillon(pad);
    if (e && e->images > 0 && n > 0) {
        float crete = 0.f;
        for (int k = 0; k < n; ++k) {
            int64_t a = e->images * k / n;
            int64_t b = std::max<int64_t>(a + 1, e->images * (k + 1) / n);
            int64_t pas = std::max<int64_t>(1, (b - a) / 256);
            float mn = 0.f, mx = 0.f;
            for (int64_t i = a; i < b && i < e->images; i += pas) {
                float s = 0.5f * (e->donnees[2 * i] + e->donnees[2 * i + 1]);
                mn = std::min(mn, s);
                mx = std::max(mx, s);
            }
            r[2 * k] = mn;
            r[2 * k + 1] = mx;
            crete = std::max(crete, std::max(-mn, mx));
        }
        if (crete > 0.f)
            for (auto& x : r) x /= crete;
    }
    return versJava(env, r);
}

// Énergie (RMS) par bloc, pour la détection des transitoires
JNIEXPORT jfloatArray JNICALL FN(enveloppe)(JNIEnv* env, jobject, jint pad, jint n) {
    n = std::max(n, 0);
    std::vector<float> r(n, 0.f);
    auto e = gMoteur.echantillon(pad);
    if (e && e->images > 0 && n > 0) {
        for (int k = 0; k < n; ++k) {
            int64_t a = e->images * k / n;
            int64_t b = std::max<int64_t>(a + 1, e->images * (k + 1) / n);
            int64_t pas = std::max<int64_t>(1, (b - a) / 128);
            double somme = 0;
            int compte = 0;
            for (int64_t i = a; i < b && i < e->images; i += pas) {
                float s = 0.5f * (e->donnees[2 * i] + e->donnees[2 * i + 1]);
                somme += s * s;
                ++compte;
            }
            r[k] = compte ? (float)std::sqrt(somme / compte) : 0.f;
        }
    }
    return versJava(env, r);
}

}  // extern "C"
