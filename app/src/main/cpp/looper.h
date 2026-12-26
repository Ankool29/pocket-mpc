// Looper audio : 4 boucles stéréo superposables, calées sur les mesures ou libres.
// Le fil d'interface prépare la mémoire et envoie des commandes ; le fil audio ne prend jamais de verrou et n'alloue rien.
#pragma once
#include <algorithm>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <memory>
#include <mutex>
#include <thread>
#include <vector>

namespace pm {

constexpr int NB_BOUCLES = 4;

class Looper {
public:
    enum Etat { VIDE = 0, ARMEE, PRISE, LECTURE, DUB, ARRET, PAUSE };  // PAUSE : repart au PLAY
    enum Commande { C_RIEN = 0, C_ARMER, C_FIN_PRISE, C_JOUER, C_ARRETER, C_DUB, C_FIN_DUB, C_ECHANGER, C_VIDER };

    std::atomic<int> retard{0};         // images entre ce qu'on entend et ce qui arrive par l'entrée audio
    std::atomic<bool> entreeUtile{false};

    // ---------- Fil d'interface ----------

    /** Prépare une prise. [images] : longueur exacte (mesures > 0) ou maximum (prise libre). */
    bool armer(int i, int mesures, int images, bool entree, bool compte, float bpm) {
        std::lock_guard<std::mutex> l(verrou);
        Boucle& b = boucles[i];
        if (b.etat.load() != VIDE || b.cmd.load() != C_RIEN || images < 1000) return false;
        auto m = std::make_shared<Memoire>();
        m->d[0].assign(2 * (size_t)images, 0.f);
        poserMemoire(b, m);
        b.mesures.store(mesures);
        b.bpm.store(bpm);
        b.longueur.store(images);
        b.annulable.store(false);
        b.entree = entree;
        b.compte = compte;
        b.cmd.store(C_ARMER, std::memory_order_release);
        return true;
    }

    /** Nouvelle couche : garde d'abord une copie pour pouvoir annuler. */
    bool dub(int i, bool entree) {
        std::lock_guard<std::mutex> l(verrou);
        Boucle& b = boucles[i];
        if (!attendreLibre(b) || b.etat.load() != LECTURE) return false;
        Memoire& m = *b.proprio;
        const int c = b.cote.load();
        m.d[1 - c] = m.d[c];
        b.annulable.store(true);
        b.entree = entree;
        b.cmd.store(C_DUB, std::memory_order_release);
        return true;
    }

    void commande(int i, int c) { boucles[i].cmd.store(c, std::memory_order_release); }

    /** Annule la dernière couche, ou la rétablit. */
    bool annuler(int i) {
        std::lock_guard<std::mutex> l(verrou);
        Boucle& b = boucles[i];
        if (b.etat.load() == DUB) b.cmd.store(C_FIN_DUB, std::memory_order_release);
        if (!attendreLibre(b) || !b.annulable.load()) return false;
        b.cmd.store(C_ECHANGER, std::memory_order_release);
        return true;
    }

    std::vector<float> lire(int i) {
        std::lock_guard<std::mutex> l(verrou);
        Boucle& b = boucles[i];
        const int e = b.etat.load();
        if (!b.proprio || e == VIDE || e == ARMEE || e == PRISE) return {};
        const auto& d = b.proprio->d[b.cote.load()];
        return std::vector<float>(d.begin(), d.begin() + std::min(d.size(), 2 * (size_t)b.longueur.load()));
    }

    std::vector<float> apercu(int i, int n) {
        std::lock_guard<std::mutex> l(verrou);
        Boucle& b = boucles[i];
        std::vector<float> r((size_t)std::max(n, 0), 0.f);
        if (!b.proprio || b.etat.load() == VIDE) return r;
        const auto& d = b.proprio->d[b.cote.load()];
        const int64_t L = std::min<int64_t>(b.longueur.load(), (int64_t)d.size() / 2);
        for (int k = 0; k < n; ++k)
            for (int64_t j = k * L / n; j < (k + 1) * L / n; j += 4) r[k] = std::max(r[k], std::max(std::fabs(d[2 * j]), std::fabs(d[2 * j + 1])));
        return r;
    }

    void charger(int i, std::vector<float> donnees, int mesures, float bpm, bool joue) {
        std::lock_guard<std::mutex> l(verrou);
        Boucle& b = boucles[i];
        viderInterne(b);
        if (donnees.size() < 2000) return;
        auto m = std::make_shared<Memoire>();
        const int images = (int)(donnees.size() / 2);
        m->d[0] = std::move(donnees);
        poserMemoire(b, m);
        b.mesures.store(mesures);
        b.bpm.store(bpm);
        b.longueur.store(images);
        b.annulable.store(false);
        b.etat.store(joue ? PAUSE : ARRET, std::memory_order_release);
    }

    void vider(int i) { std::lock_guard<std::mutex> l(verrou); viderInterne(boucles[i]); }
    void volume(int i, float v) { boucles[i].vol.store(std::clamp(v, 0.f, 1.5f)); }

    /** état, position 0..1, secondes, mesures, version, annulable, écriture en cours, tempo de la prise */
    std::vector<float> etats(float fs) {
        std::vector<float> r;
        for (auto& b : boucles) {
            const float L = (float)std::max(1, b.longueur.load());
            for (float v : {(float)b.etat.load(), b.posAffichee.load() / L, (b.mesures.load() == 0 && b.etat.load() == PRISE ? (float)b.posAffichee.load() : L) / fs,
                            (float)b.mesures.load(), (float)b.version.load(), b.annulable.load() ? 1.f : 0.f, b.ecriture.load() ? 1.f : 0.f, b.bpm.load()}) r.push_back(v);
        }
        return r;
    }

    /** Export hors ligne : mêmes sons, relancés au PLAY. */
    void copierDepuis(Looper& src) {
        std::lock_guard<std::mutex> l(src.verrou);
        for (int i = 0; i < NB_BOUCLES; ++i) {
            Boucle &b = boucles[i], &s = src.boucles[i];
            const int e = s.etat.load();
            if (e != LECTURE && e != DUB && e != PAUSE) continue;
            poserMemoire(b, s.proprio);
            b.cote.store(s.cote.load());
            b.longueur.store(s.longueur.load());
            b.mesures.store(s.mesures.load());
            b.vol.store(s.vol.load());
            b.etat.store(PAUSE);
        }
    }

    // ---------- Fil audio ----------

    void surPlay() {
        depart = true;
        for (auto& b : boucles) {
            const int e = b.etat.load();
            if (e == DUB) finDub(b);
            if (e == LECTURE || e == DUB) b.etat.store(PAUSE);
            b.compte = false;  // une boucle armée partira avec la séquence
        }
    }

    void surStop() {
        for (auto& b : boucles) {
            const int e = b.etat.load();
            if (e == DUB) finDub(b);
            if (e == LECTURE || e == DUB) b.etat.store(PAUSE);
            if (e == ARMEE) b.etat.store(VIDE);
            if (e == PRISE) {
                if (b.mesures.load() == 0 && b.r >= 4800) { b.longueur.store(b.r); b.etat.store(PAUSE); }
                else { b.ecrit = 0; b.ecriture.store(false); b.etat.store(VIDE); }  // prise calée incomplète : abandonnée
            }
            b.attendBarre = false;
        }
        depart = false;
    }

    void surDecompteFini() { compteFini = true; }

    /** [o] : son de l'app (enregistré puis mélangé aux boucles) ; [entree] : entrée audio ou nul. [barre] : une mesure commence ici. */
    void traiter(float* o, const float* entree, int n, float fs, bool lecture, bool barre) {
        passages.fetch_add(1, std::memory_order_release);
        Boucle* ref = nullptr;
        for (auto& b : boucles) {
            const int e = b.etat.load(std::memory_order_acquire);
            if ((e == LECTURE || e == DUB) && b.mesures.load() > 0) { ref = &b; break; }
        }
        bool active = false;
        for (auto& b : boucles) {
            commander(b, lecture, ref);
            active |= b.etat.load(std::memory_order_relaxed) != VIDE || b.ecrit;
        }
        if (active) {
            float mix[2 * 512];
            n = std::min(n, 512);
            std::fill(mix, mix + 2 * n, 0.f);
            // Départ des boucles armées : même image pour toutes, trouvé avant que la référence avance
            int dansRef = n;
            if (!lecture && ref) {
                const int bf = std::max(1, ref->longueur.load() / ref->mesures.load());
                dansRef = (bf - ref->pos % bf) % bf;
            }
            for (auto& b : boucles) une(b, o, entree, mix, n, fs, lecture, barre, ref != nullptr, dansRef);
            for (int k = 0; k < 2 * n; ++k) o[k] += mix[k];
        }
        if (barre) depart = false;
        compteFini = false;
    }

private:
    struct Memoire { std::vector<float> d[2]; };
    struct Boucle {
        std::atomic<int> etat{VIDE}, cmd{C_RIEN}, longueur{0}, mesures{0}, cote{0}, posAffichee{0}, version{0};
        std::atomic<bool> annulable{false}, ecriture{false};
        std::atomic<float> vol{1.f}, bpm{120.f};
        std::atomic<Memoire*> memoire{nullptr};
        std::shared_ptr<Memoire> proprio;
        bool entree = false, compte = false;  // posés avant la commande
        // fil audio
        bool attendBarre = false;
        int pos = 0;
        int ecrit = 0;       // 0 rien, 1 prise, 2 couche ajoutée
        int r = 0;           // images depuis le début de l'enregistrement
        int depuis = 0, fin = -1, decal = 0;
        float gs = 0.f, gv = 1.f;
    };
    Boucle boucles[NB_BOUCLES];
    std::mutex verrou;  // fils d'interface entre eux seulement
    std::atomic<uint64_t> passages{0};
    std::vector<std::pair<std::shared_ptr<Memoire>, uint64_t>> anciennes;
    bool depart = false, compteFini = false;
    static constexpr int FONDU = 240;  // 5 ms

    void poserMemoire(Boucle& b, std::shared_ptr<Memoire> m) {
        const uint64_t p = passages.load(std::memory_order_acquire);
        anciennes.erase(std::remove_if(anciennes.begin(), anciennes.end(), [p](auto& a) { return p >= a.second + 3; }), anciennes.end());
        if (b.proprio) anciennes.push_back({b.proprio, p});
        b.cote.store(0);
        b.proprio = std::move(m);
        b.memoire.store(b.proprio.get(), std::memory_order_release);
    }

    static bool attendreLibre(Boucle& b) {
        for (int k = 0; k < 400; ++k) {
            if (b.cmd.load(std::memory_order_acquire) == C_RIEN && !b.ecriture.load(std::memory_order_acquire)) return true;
            std::this_thread::sleep_for(std::chrono::milliseconds(2));
        }
        return false;
    }

    void viderInterne(Boucle& b) {
        if (b.etat.load() == VIDE && b.cmd.load() == C_RIEN) return;
        b.cmd.store(C_VIDER, std::memory_order_release);
        for (int k = 0; k < 100 && b.cmd.load(std::memory_order_acquire) != C_RIEN; ++k) std::this_thread::sleep_for(std::chrono::milliseconds(2));
        if (b.cmd.exchange(C_RIEN) != C_RIEN) { b.etat.store(VIDE); b.ecriture.store(false); b.ecrit = 0; }  // son arrêté : le fil audio ne tourne pas
    }

    void finDub(Boucle& b) { if (b.ecrit == 2 && b.fin < 0) b.fin = b.r; }

    void commander(Boucle& b, bool lecture, Boucle* ref) {
        const int c = b.cmd.load(std::memory_order_acquire);
        if (c == C_RIEN) return;
        const int e = b.etat.load();
        switch (c) {
            case C_ARMER: b.etat.store(ARMEE); b.pos = 0; b.ecrit = 0; break;
            case C_FIN_PRISE:
                if (e == ARMEE) b.etat.store(VIDE);
                else if (e == PRISE && b.mesures.load() == 0 && b.r >= 4800) { b.longueur.store(b.r); b.etat.store(LECTURE); b.pos = 0; b.gs = 1.f; }
                else if (e == PRISE) { b.ecrit = 0; b.ecriture.store(false); b.etat.store(VIDE); }
                break;
            case C_JOUER:
                if (e != ARRET && e != PAUSE) break;
                if (lecture && b.mesures.load() > 0) { b.etat.store(PAUSE); b.attendBarre = true; }
                else { b.pos = ref ? ref->pos % std::max(1, b.longueur.load()) : 0; b.gs = ref ? 0.f : 1.f; b.etat.store(LECTURE); }
                break;
            case C_ARRETER:
                if (e == DUB) finDub(b);
                if (e == LECTURE || e == DUB || e == PAUSE) b.etat.store(ARRET);
                b.attendBarre = false;
                break;
            case C_DUB:
                if (e != LECTURE) break;
                b.ecrit = 2; b.r = 0; b.fin = -1; b.depuis = b.pos;
                b.decal = b.entree ? retard.load() : 0;
                b.ecriture.store(true);
                b.etat.store(DUB);
                break;
            case C_FIN_DUB: if (e == DUB) { finDub(b); b.etat.store(LECTURE); } break;
            case C_ECHANGER: b.cote.store(1 - b.cote.load()); b.version.fetch_add(1); break;
            case C_VIDER: b.etat.store(VIDE); b.ecrit = 0; b.gs = 0.f; b.attendBarre = false; b.ecriture.store(false); b.posAffichee.store(0); break;
        }
        b.cmd.store(C_RIEN, std::memory_order_release);
    }

    void une(Boucle& b, const float* o, const float* entree, float* mix, int n, float fs, bool lecture, bool barre, bool refJoue, int dansRef) {
        int e = b.etat.load(std::memory_order_acquire);
        if (e == VIDE && !b.ecrit) return;
        Memoire* m = b.memoire.load(std::memory_order_acquire);
        if (!m) return;
        float* d = m->d[b.cote.load()].data();
        int L = std::max(1, b.longueur.load());
        const int bars = b.mesures.load();
        int debut = 0;  // image du bloc où une prise armée commence
        if (e == ARMEE) {
            if (b.compte) debut = compteFini ? 0 : n;
            else if (bars == 0) debut = 0;
            else if (lecture) debut = barre ? 0 : n;
            else debut = refJoue ? dansRef : 0;
            if (debut < n) {
                b.ecrit = 1; b.r = 0; b.fin = -1; b.depuis = 0;
                b.decal = b.entree ? retard.load() : 0;
                b.ecriture.store(true);
                b.etat.store(e = PRISE);
            }
        }
        if (barre && lecture) {
            if (e == PAUSE && (depart || b.attendBarre)) { b.etat.store(e = LECTURE); b.pos = 0; b.gs = 1.f; b.attendBarre = false; }
            else if ((e == LECTURE || e == DUB) && bars > 0) {  // recale les écarts d'arrondi (moins d'une image par mesure)
                const double bf = (double)L / bars;
                const int cible = (int)std::lround(std::lround(b.pos / bf) * bf);
                if (cible != b.pos && std::abs(cible - b.pos) < 64 && !b.ecrit) b.pos = cible % L;
            }
        }
        const float pas = 1.f / FONDU, vol = b.vol.load();
        for (int i = 0; i < n; ++i) {
            if (b.ecrit && i >= debut) {
                const float* src = b.entree ? entree : o;
                const float g = src ? src[2 * i] : 0.f, dr = src ? src[2 * i + 1] : 0.f;
                const int w = b.r - b.decal;
                if (b.ecrit == 1) {
                    if (w >= 0 && w < L) { d[2 * w] += g; d[2 * w + 1] += dr; }
                    else if (w >= L) {  // la fin du son est fondue sur le début : pas de clic au raccord
                        const int k = w - L;
                        if (k < FONDU && k < L) { const float f = 1.f - k * pas; d[2 * k] += g * f; d[2 * k + 1] += dr * f; }
                        else finEcriture(b);
                    }
                } else if (w >= 0) {
                    float f = std::min(1.f, (w + 1) * pas);
                    if (b.fin >= 0 && w >= b.fin) f = std::min(f, 1.f - (w - b.fin) * pas);
                    if (f <= 0.f) finEcriture(b);
                    else { const int k = (int)(((int64_t)b.depuis + w) % L); d[2 * k] += g * f; d[2 * k + 1] += dr * f; }
                }
                ++b.r;
                if (e == PRISE && b.r >= L) { b.etat.store(e = LECTURE); b.pos = 0; b.gs = 1.f; continue; }
            }
            const bool joue = e == LECTURE || e == DUB;
            b.gs = joue ? std::min(1.f, b.gs + pas) : std::max(0.f, b.gs - pas);
            if (e == PRISE || e == ARMEE || (!joue && b.gs <= 0.f)) continue;
            if (b.pos >= L) b.pos = 0;
            b.gv += (vol - b.gv) * 0.002f;
            mix[2 * i] += d[2 * b.pos] * b.gs * b.gv;
            mix[2 * i + 1] += d[2 * b.pos + 1] * b.gs * b.gv;
            if (++b.pos >= L) b.pos = 0;
        }
        b.posAffichee.store(e == PRISE ? b.r : b.pos);
        (void)fs;
    }

    void finEcriture(Boucle& b) { b.ecrit = 0; b.version.fetch_add(1); b.ecriture.store(false, std::memory_order_release); }
};

}  // namespace pm
