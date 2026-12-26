// Sortie audio Oboe (faible latence) et pont JNI vers com.ankool29.pocketmpc.audio.Moteur
#include <jni.h>
#include <oboe/Oboe.h>
#include <unistd.h>

#include <algorithm>
#include <cmath>
#include <cstring>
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
        // Tampon minimal (1 rafale), agrandi seulement si le son craque (LatencyTuner d'Oboe)
        s->setBufferSizeInFrames(s->getFramesPerBurst());
        reglage = std::make_unique<oboe::LatencyTuner>(*s);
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
            reglage.reset();
            flux.reset();
        }
    }

    int frequence() {
        std::lock_guard<std::mutex> l(verrou);
        return flux ? flux->getSampleRate() : 0;
    }

    float latence() {
        std::lock_guard<std::mutex> l(verrou);
        if (!flux) return -1.f;
        auto r = flux->calculateLatencyMillis();
        return r ? (float)r.value() : -1.f;
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* s, void* donnees, int32_t n) override {
        gMoteur.rendre(static_cast<float*>(donnees), n, (float)s->getSampleRate());
        if (reglage) reglage->tune();
        return oboe::DataCallbackResult::Continue;
    }

    // Casque branché/débranché : on rouvre le flux sur la nouvelle sortie.
    void onErrorAfterClose(oboe::AudioStream*, oboe::Result r) override {
        if (r != oboe::Result::ErrorDisconnected) return;
        {
            std::lock_guard<std::mutex> l(verrou);
            reglage.reset();
            flux.reset();
        }
        ouvrir();
    }

private:
    std::mutex verrou;
    std::shared_ptr<oboe::AudioStream> flux;
    std::unique_ptr<oboe::LatencyTuner> reglage;
};

Sortie gSortie;

jfloatArray versJava(JNIEnv* env, const std::vector<float>& v) {
    jfloatArray t = env->NewFloatArray((jsize)v.size());
    env->SetFloatArrayRegion(t, 0, (jsize)v.size(), v.data());
    return t;
}

bool ecrireTout(int fd, const void* d, size_t n) {
    const char* p = static_cast<const char*>(d);
    while (n > 0) {
        ssize_t w = ::write(fd, p, n);
        if (w <= 0) return false;
        p += w;
        n -= (size_t)w;
    }
    return true;
}

// WAV 16 bits stéréo, puis fermeture du descripteur.
bool ecrireWav(int fd, const std::vector<int16_t>& d, int fs) {
    if (d.empty()) {
        ::close(fd);
        return false;
    }
    uint8_t h[44];
    auto u32 = [&](int o, uint32_t v) { for (int i = 0; i < 4; ++i) h[o + i] = (v >> (8 * i)) & 0xFF; };
    auto u16 = [&](int o, uint16_t v) { h[o] = v & 0xFF; h[o + 1] = (v >> 8) & 0xFF; };
    const uint32_t taille = (uint32_t)(d.size() * 2);
    std::memcpy(h, "RIFF", 4);
    u32(4, 36 + taille);
    std::memcpy(h + 8, "WAVEfmt ", 8);
    u32(16, 16);
    u16(20, 1);
    u16(22, 2);
    u32(24, (uint32_t)fs);
    u32(28, (uint32_t)fs * 4);
    u16(32, 4);
    u16(34, 16);
    std::memcpy(h + 36, "data", 4);
    u32(40, taille);
    bool ok = ecrireTout(fd, h, 44) && ecrireTout(fd, d.data(), taille);
    ::close(fd);
    return ok;
}
}  // namespace

#define FN(nom) Java_com_ankool29_pocketmpc_audio_Moteur_##nom

extern "C" {

JNIEXPORT jboolean JNICALL FN(demarrer)(JNIEnv*, jobject) { return gSortie.ouvrir(); }
JNIEXPORT void JNICALL FN(arreter)(JNIEnv*, jobject) { gSortie.fermer(); }
JNIEXPORT jfloat JNICALL FN(latenceMs)(JNIEnv*, jobject) { return gSortie.latence(); }

JNIEXPORT void JNICALL FN(jouer)(JNIEnv*, jobject, jint pad, jfloat vel) { gMoteur.jouer(pad, vel); }
JNIEXPORT void JNICALL FN(jouerAccord)(JNIEnv*, jobject, jint pad, jfloat vel, jfloat accord) {
    gMoteur.jouer(pad, vel, -1.f, -1.f, accord);
}
JNIEXPORT void JNICALL FN(jouerTranche)(JNIEnv*, jobject, jint pad, jfloat vel, jfloat debut, jfloat fin) {
    gMoteur.jouer(pad, vel, debut, fin);
}
JNIEXPORT void JNICALL FN(relacher)(JNIEnv*, jobject, jint pad) { gMoteur.relacher(pad); }
JNIEXPORT void JNICALL FN(definirArp)(JNIEnv*, jobject, jboolean a, jint mode, jint grille, jint oct, jfloat duree) { gMoteur.definirArp(a, mode, grille, oct, duree); }
JNIEXPORT void JNICALL FN(toutVider)(JNIEnv*, jobject) { gMoteur.toutVider(); }
JNIEXPORT void JNICALL FN(relacherAccord)(JNIEnv*, jobject, jint pad, jfloat accord) { gMoteur.relacher(pad, accord); }
JNIEXPORT void JNICALL FN(reglerSynth)(JNIEnv*, jobject, jint t, jint k, jfloat v) { gMoteur.reglerSynth(t, k, v); }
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
JNIEXPORT void JNICALL FN(chargerCouche)(JNIEnv* env, jobject, jint pad, jint c, jfloatArray donnees, jfloat freq) {
    auto e = std::make_shared<Echantillon>();
    jsize n = env->GetArrayLength(donnees);
    e->donnees.resize(n);
    env->GetFloatArrayRegion(donnees, 0, n, e->donnees.data());
    e->images = n / 2;
    e->frequence = freq;
    gMoteur.definirCouche(pad, c, e);
}
JNIEXPORT void JNICALL FN(viderCouche)(JNIEnv*, jobject, jint pad, jint c) { gMoteur.definirCouche(pad, c, nullptr); }
JNIEXPORT void JNICALL FN(ecouter)(JNIEnv* env, jobject, jfloatArray donnees, jfloat freq) {
    auto e = std::make_shared<Echantillon>();
    jsize n = env->GetArrayLength(donnees);
    e->donnees.resize(n);
    env->GetFloatArrayRegion(donnees, 0, n, e->donnees.data());
    e->images = n / 2;
    e->frequence = freq;
    gMoteur.ecouter(e);
}
JNIEXPORT void JNICALL FN(arreterEcoute)(JNIEnv*, jobject) { gMoteur.ecouter(nullptr); }
JNIEXPORT void JNICALL FN(resampleArmer)(JNIEnv*, jobject, jint secondes, jboolean auPlay) {
    float fs = 48000.f;
    { auto l = gSortie.frequence(); if (l > 0) fs = (float)l; }
    gMoteur.resampleArmer((int)(secondes * fs), auPlay);
}
JNIEXPORT void JNICALL FN(decompte)(JNIEnv*, jobject, jint temps, jfloat bpm) { gMoteur.decompteFini(); gMoteur.decompte(temps, bpm); }

// ---------- Looper ----------
static float freqSortie() { const int f = gSortie.frequence(); return f > 0 ? (float)f : 48000.f; }
static bool boucleValide(int i) { return i >= 0 && i < NB_BOUCLES; }
JNIEXPORT jboolean JNICALL FN(looperArmer)(JNIEnv*, jobject, jint i, jint mesures, jboolean entree) { return gMoteur.looperArmer(i, mesures, entree, freqSortie()); }
JNIEXPORT jboolean JNICALL FN(looperDub)(JNIEnv*, jobject, jint i, jboolean entree) { return boucleValide(i) && gMoteur.looper.dub(i, entree); }
JNIEXPORT jboolean JNICALL FN(looperAnnuler)(JNIEnv*, jobject, jint i) { return boucleValide(i) && gMoteur.looper.annuler(i); }
JNIEXPORT void JNICALL FN(looperCommande)(JNIEnv*, jobject, jint i, jint c) { if (boucleValide(i)) gMoteur.looper.commande(i, c); }
JNIEXPORT void JNICALL FN(looperVider)(JNIEnv*, jobject, jint i) { if (boucleValide(i)) gMoteur.looper.vider(i); }
JNIEXPORT void JNICALL FN(looperVolume)(JNIEnv*, jobject, jint i, jfloat v) { if (boucleValide(i)) gMoteur.looper.volume(i, v); }
JNIEXPORT void JNICALL FN(looperRetard)(JNIEnv*, jobject, jfloat ms) { gMoteur.looper.retard.store((int)(std::max(0.f, ms) * freqSortie() / 1000.f)); }
JNIEXPORT jfloatArray JNICALL FN(looperEtats)(JNIEnv* env, jobject) { return versJava(env, gMoteur.looper.etats(freqSortie())); }
JNIEXPORT jfloatArray JNICALL FN(looperApercu)(JNIEnv* env, jobject, jint i, jint n) { return versJava(env, boucleValide(i) ? gMoteur.looper.apercu(i, n) : std::vector<float>()); }
JNIEXPORT jfloatArray JNICALL FN(looperLire)(JNIEnv* env, jobject, jint i) { return versJava(env, boucleValide(i) ? gMoteur.looper.lire(i) : std::vector<float>()); }
JNIEXPORT void JNICALL FN(looperCharger)(JNIEnv* env, jobject, jint i, jfloatArray d, jint mesures, jfloat bpm, jboolean joue) {
    if (!boucleValide(i)) return;
    std::vector<float> v((size_t)env->GetArrayLength(d));
    env->GetFloatArrayRegion(d, 0, (jsize)v.size(), v.data());
    gMoteur.looper.charger(i, std::move(v), mesures, bpm, joue);
}
JNIEXPORT void JNICALL FN(monitorAudible)(JNIEnv*, jobject, jboolean oui) { gMoteur.monitorAudible.store(oui); }
JNIEXPORT jint JNICALL FN(decompteRestant)(JNIEnv*, jobject) { return gMoteur.decompteRestant(); }
JNIEXPORT jboolean JNICALL FN(decompteFini)(JNIEnv*, jobject) { return gMoteur.decompteFini(); }
JNIEXPORT void JNICALL FN(resampleStop)(JNIEnv*, jobject) { gMoteur.resampleStop(); }
JNIEXPORT jfloatArray JNICALL FN(resampleEtat)(JNIEnv* env, jobject) {
    return versJava(env, {(float)gMoteur.resampleEtat(), (float)gMoteur.resampleImages(), gMoteur.resampleFs(), gMoteur.resampleCrete()});
}
JNIEXPORT jfloatArray JNICALL FN(resampleLire)(JNIEnv* env, jobject) { return versJava(env, gMoteur.resampleLire()); }
JNIEXPORT void JNICALL FN(monitor)(JNIEnv* env, jobject, jfloatArray donnees, jint images) {
    jfloat* d = env->GetFloatArrayElements(donnees, nullptr);
    gMoteur.monitorEcrire(d, images);
    env->ReleaseFloatArrayElements(donnees, d, JNI_ABORT);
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

// n paires (min, max) entre les fractions [de, a] du son, normalisées sur la crête de tout le son
static std::vector<float> apercuPlage(int pad, int n, float de, float jusqua) {
    n = std::max(n, 0);
    std::vector<float> r(2 * n, 0.f);
    auto e = gMoteur.echantillon(pad);
    if (e && e->images > 0 && n > 0) {
        float crete = 0.f;
        for (int64_t i = 0; i < e->images; i += std::max<int64_t>(1, e->images / 8000))
            crete = std::max(crete, std::fabs(0.5f * (e->donnees[2 * i] + e->donnees[2 * i + 1])));
        const int64_t i0 = (int64_t)(std::clamp(de, 0.f, 1.f) * e->images);
        const int64_t i1 = std::max<int64_t>(i0 + n, (int64_t)(std::clamp(jusqua, 0.f, 1.f) * e->images));
        const int64_t largeur = i1 - i0;
        for (int k = 0; k < n; ++k) {
            int64_t a = i0 + largeur * k / n;
            int64_t b = std::max<int64_t>(a + 1, i0 + largeur * (k + 1) / n);
            int64_t pas = std::max<int64_t>(1, (b - a) / 256);
            float mn = 0.f, mx = 0.f;
            for (int64_t i = a; i < b && i < e->images; i += pas) {
                float s = 0.5f * (e->donnees[2 * i] + e->donnees[2 * i + 1]);
                mn = std::min(mn, s);
                mx = std::max(mx, s);
            }
            r[2 * k] = mn;
            r[2 * k + 1] = mx;
        }
        if (crete > 0.f)
            for (auto& x : r) x = std::clamp(x / crete, -1.f, 1.f);
    }
    return r;
}

JNIEXPORT jfloatArray JNICALL FN(apercu)(JNIEnv* env, jobject, jint pad, jint n) { return versJava(env, apercuPlage(pad, n, 0.f, 1.f)); }
JNIEXPORT jfloatArray JNICALL FN(apercuPlage)(JNIEnv* env, jobject, jint pad, jint n, jfloat de, jfloat a) {
    return versJava(env, apercuPlage(pad, n, de, a));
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

// ---------- Séquences et Song ----------

JNIEXPORT void JNICALL FN(publierSequence)(JNIEnv* env, jobject, jint index, jintArray ticks, jintArray pads, jfloatArray vels,
                                           jintArray longueurs, jlongArray sauts, jfloatArray accords, jint longueur,
                                           jfloat bpm, jint swingUnite, jint swing, jintArray longueursTracks,
                                           jfloatArray probas, jintArray ratchets, jintArray lignes) {
    jsize n = env->GetArrayLength(ticks);
    std::vector<jint> t(n), p(n), l(n);
    std::vector<jfloat> v(n), a(n);
    std::vector<jlong> s(n);
    if (n > 0) {
        env->GetIntArrayRegion(ticks, 0, n, t.data());
        env->GetIntArrayRegion(pads, 0, n, p.data());
        env->GetFloatArrayRegion(vels, 0, n, v.data());
        env->GetIntArrayRegion(longueurs, 0, n, l.data());
        env->GetLongArrayRegion(sauts, 0, n, s.data());
        env->GetFloatArrayRegion(accords, 0, n, a.data());
    }
    auto seq = std::make_shared<Sequence>();
    seq->notes.reserve(n);
    std::vector<jfloat> pr(n, 1.f);
    std::vector<jint> ra(n, 1);
    if (n > 0 && env->GetArrayLength(probas) >= n) env->GetFloatArrayRegion(probas, 0, n, pr.data());
    if (n > 0 && env->GetArrayLength(ratchets) >= n) env->GetIntArrayRegion(ratchets, 0, n, ra.data());
    for (jsize i = 0; i < n; ++i) {
        NoteSeq ns{t[i], p[i], v[i], l[i], (int64_t)s[i], a[i]};
        ns.proba = pr[i];
        ns.ratchet = ra[i];
        seq->notes.push_back(ns);
    }
    std::stable_sort(seq->notes.begin(), seq->notes.end(), [](const NoteSeq& x, const NoteSeq& y) { return x.tick < y.tick; });
    // Rangées (pad, pas, nombre de pas, sens) et index de leurs notes
    jsize nl = env->GetArrayLength(lignes) / 4;
    if (nl > 0) {
        std::vector<jint> li(nl * 4);
        env->GetIntArrayRegion(lignes, 0, nl * 4, li.data());
        seq->ligneDe.assign(NB_PADS, -1);
        for (jsize k = 0; k < nl; ++k) {
            const int pad = li[4 * k];
            if (pad < 0 || pad >= NB_PADS) continue;
            seq->ligneDe[pad] = (int16_t)seq->lignes.size();
            seq->lignes.push_back({pad, std::max<jint>(1, li[4 * k + 1]), std::max<jint>(1, li[4 * k + 2]), li[4 * k + 3], {}});
        }
        for (int32_t i = 0; i < (int32_t)seq->notes.size(); ++i) {
            const int pad = seq->notes[i].pad;
            if (pad >= 0 && pad < NB_PADS && seq->ligneDe[pad] >= 0) seq->lignes[seq->ligneDe[pad]].notes.push_back(i);
        }
    }
    seq->longueur = std::max<jint>(longueur, 1);
    seq->bpm = bpm;
    seq->swingUnite = std::max<jint>(swingUnite, 1);
    seq->swing = swing;
    if (env->GetArrayLength(longueursTracks) >= NB_TRACKS) env->GetIntArrayRegion(longueursTracks, 0, NB_TRACKS, seq->longueurTrack);
    gMoteur.publierSequence(index, seq);
}

JNIEXPORT void JNICALL FN(publierSong)(JNIEnv* env, jobject, jintArray seqs, jintArray reps) {
    jsize n = env->GetArrayLength(seqs);
    std::vector<jint> s(n), r(n);
    if (n > 0) {
        env->GetIntArrayRegion(seqs, 0, n, s.data());
        env->GetIntArrayRegion(reps, 0, n, r.data());
    }
    auto so = std::make_shared<Song>();
    for (jsize i = 0; i < n; ++i) so->etapes.emplace_back(s[i], r[i]);
    gMoteur.publierSong(so);
}
JNIEXPORT void JNICALL FN(definirModeSong)(JNIEnv*, jobject, jboolean v) { gMoteur.definirModeSong(v); }
JNIEXPORT void JNICALL FN(definirChangement)(JNIEnv*, jobject, jint m) { gMoteur.definirChangement(m); }
JNIEXPORT void JNICALL FN(definirBoucleSong)(JNIEnv*, jobject, jint e) { gMoteur.definirBoucleSong(e); }
JNIEXPORT void JNICALL FN(choisirSequence)(JNIEnv*, jobject, jint i) { gMoteur.choisirSequence(i); }
JNIEXPORT void JNICALL FN(demarrerLecture)(JNIEnv*, jobject, jboolean decompte) { gMoteur.demarrerLecture(decompte); }
JNIEXPORT void JNICALL FN(arreterLecture)(JNIEnv*, jobject) { gMoteur.arreterLecture(); }
JNIEXPORT void JNICALL FN(definirEnregistrement)(JNIEnv*, jobject, jboolean v) { gMoteur.definirEnregistrement(v); }
JNIEXPORT void JNICALL FN(definirMetronome)(JNIEnv*, jobject, jint v) { gMoteur.definirMetronome(v); }
JNIEXPORT void JNICALL FN(definirRepeat)(JNIEnv*, jobject, jint grille) { gMoteur.definirRepeat(grille); }
JNIEXPORT void JNICALL FN(repeatDebut)(JNIEnv*, jobject, jint voie, jint pad, jfloat vel, jfloat accord) {
    gMoteur.repeatDebut(voie, pad, vel, accord);
}
JNIEXPORT void JNICALL FN(repeatFin)(JNIEnv*, jobject, jint voie) { gMoteur.repeatFin(voie); }
JNIEXPORT void JNICALL FN(reglerFx)(JNIEnv*, jobject, jint i, jfloat v) { gMoteur.reglerFx(i, v); }
JNIEXPORT void JNICALL FN(reglerTrack)(JNIEnv*, jobject, jint t, jfloat gain) { gMoteur.reglerTrack(t, gain); }
JNIEXPORT void JNICALL FN(reglerInsert)(JNIEnv* env, jobject, jint t, jint slot, jint type, jfloatArray valeurs) {
    float p[NB_PARAMS_INSERT] = {0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f};
    const int n = std::min((int)env->GetArrayLength(valeurs), NB_PARAMS_INSERT);
    env->GetFloatArrayRegion(valeurs, 0, n, p);
    gMoteur.reglerInsert(t, slot, type, p);
}
JNIEXPORT void JNICALL FN(reglerTrackMix)(JNIEnv*, jobject, jint t, jfloat pan, jfloat rev, jfloat del) { gMoteur.reglerTrackMix(t, pan, rev, del); }
JNIEXPORT void JNICALL FN(reglerSoloPads)(JNIEnv*, jobject, jint t, jboolean v) { gMoteur.reglerSoloPads(t, v); }

// Crête des 64 pads de la track depuis la dernière lecture
JNIEXPORT jfloatArray JNICALL FN(niveauxPads)(JNIEnv* env, jobject, jint t) {
    std::vector<float> r(PADS_PAR_TRACK);
    for (int i = 0; i < PADS_PAR_TRACK; ++i) r[i] = gMoteur.lireNiveauPad(t * PADS_PAR_TRACK + i);
    return versJava(env, r);
}
JNIEXPORT void JNICALL FN(reglerVelociteTrack)(JNIEnv*, jobject, jint t, jfloat v) { gMoteur.reglerVelociteTrack(t, v); }

// Crête de chaque track depuis la dernière lecture (vumètres)
JNIEXPORT jfloatArray JNICALL FN(niveaux)(JNIEnv* env, jobject) {
    std::vector<float> r(NB_TRACKS);
    for (int t = 0; t < NB_TRACKS; ++t) r[t] = gMoteur.lireNiveau(t);
    return versJava(env, r);
}

// [tick (négatif pendant le décompte), tour, lecture 0/1, séquence jouée, étape du Song]
JNIEXPORT jlongArray JNICALL FN(position)(JNIEnv* env, jobject) {
    jlong r[7] = {gMoteur.positionTick(), gMoteur.positionTour(), gMoteur.enLecture() ? 1 : 0,
                  gMoteur.seqAffichee(), gMoteur.etapeAffichee(), gMoteur.positionAbs(), gMoteur.origine()};
    jlongArray t = env->NewLongArray(7);
    env->SetLongArrayRegion(t, 0, 7, r);
    return t;
}

// Frappes enregistrées : 7 valeurs (tick, pad, vélocité x 1000 ou -1000, tour, accord x 100, exacte, séquence)
JNIEXPORT jlongArray JNICALL FN(lireEnregistrements)(JNIEnv* env, jobject) {
    std::vector<jlong> r;
    Frappe f;
    while (gMoteur.lireFrappe(f)) {
        r.push_back(f.tick);
        r.push_back(f.pad);
        r.push_back(f.velocite < 0.f ? -1000 : (jlong)std::lround(f.velocite * 1000.f));
        r.push_back(f.tour);
        r.push_back((jlong)std::lround(f.accord * 100.f));
        r.push_back(f.exacte);
        r.push_back(f.seq);
    }
    jlongArray t = env->NewLongArray((jsize)r.size());
    if (!r.empty()) env->SetLongArrayRegion(t, 0, (jsize)r.size(), r.data());
    return t;
}

// ---------- Export WAV (moteur à part, hors ligne) ----------

JNIEXPORT jboolean JNICALL FN(exporterWav)(JNIEnv*, jobject, jint fd, jboolean song, jint tours) {
    auto m = std::make_unique<Moteur>();
    m->copierDepuis(gMoteur);
    return ecrireWav(fd, m->rendreHorsLigne(song, tours, 48000.f), 48000);
}

JNIEXPORT jboolean JNICALL FN(exporterTrack)(JNIEnv*, jobject, jint fd, jint seq, jint track) {
    auto m = std::make_unique<Moteur>();
    m->copierDepuis(gMoteur);
    return ecrireWav(fd, m->rendreTrack(seq, track, 48000.f), 48000);
}

JNIEXPORT jboolean JNICALL FN(exporterPad)(JNIEnv*, jobject, jint fd, jint pad) {
    auto m = std::make_unique<Moteur>();
    m->copierDepuis(gMoteur);
    return ecrireWav(fd, m->rendrePad(pad, 48000.f), 48000);
}

}  // extern "C"
