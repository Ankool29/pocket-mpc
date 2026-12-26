// Tests du moteur audio, compilés sur le serveur de GitHub (sans Android) avant l'APK.
// Chaque vérification qui échoue affiche ÉCHEC et le programme rend 1 : l'APK n'est pas construit.
#include "moteur.h"
#include <cstdio>
#include <cmath>
#include <vector>
#include <thread>
#include <chrono>
#include <string>
#include <algorithm>
using namespace pm;

static int echecs = 0;
#define VERIFIER(cond, ...) do { if (cond) { printf("ok      "); } else { printf("ÉCHEC   "); ++echecs; } printf(__VA_ARGS__); printf("\n"); } while (0)

static std::shared_ptr<Echantillon> clic() {
    auto e = std::make_shared<Echantillon>();
    e->donnees.assign(2 * 40, 0.f); e->donnees[0] = e->donnees[1] = 1.f; e->images = 40; e->frequence = 48000;
    return e;
}
// Un appel = 1 tick (250 images à 120 BPM, 48 kHz) : on note les ticks où le pad sonne.
static std::vector<int> ticksJoues(Moteur& m, int ticks) {
    std::vector<int> r; float b[2 * 250];
    for (int t = 0; t < ticks; t++) { m.rendre(b, 250, 48000.f); float e = 0; for (float x : b) e += std::fabs(x); if (e > 0.05f) r.push_back(t); }
    return r;
}
static std::shared_ptr<Sequence> rangee(int sens, std::vector<NoteSeq> notes) {
    auto s = std::make_shared<Sequence>(); s->longueur = 384; s->notes = notes;
    std::sort(s->notes.begin(), s->notes.end(), [](auto& a, auto& b) { return a.tick < b.tick; });
    s->ligneDe.assign(NB_PADS, -1); s->ligneDe[0] = 0; s->lignes.push_back({0, 24, 3, sens, {}});
    for (int i = 0; i < (int)s->notes.size(); i++) if (s->notes[i].pad == 0) s->lignes[0].notes.push_back(i);
    return s;
}
static std::string texte(const std::vector<int>& v) { std::string s; for (int x : v) s += std::to_string(x) + " "; return s; }

int main() {
    // 1. Séquenceur : notes placées au bon tick
    { Moteur m; m.definir(0, clic()); m.definirMetronome(0); m.regler(0, MODE, 0);
      auto s = std::make_shared<Sequence>(); s->longueur = 96; s->notes = {{0, 0, 1.f, 12, -1, 0.f}, {48, 0, 1.f, 12, -1, 0.f}};
      m.publierSequence(0, s); m.demarrerLecture(false);
      auto t = ticksJoues(m, 200);
      VERIFIER(t == std::vector<int>({0, 48, 96, 144, 192}), "séquence en boucle : %s", texte(t).c_str()); }
    // 2. Rangées OXI : avant, arrière, aller-retour
    const std::vector<std::vector<int>> attendu = {{0, 48, 72, 120, 144, 192}, {0, 48, 72, 120, 144, 192}, {0, 48, 96, 144, 192}};
    for (int sens = 0; sens < 3; sens++) {
        Moteur m; m.definir(0, clic()); m.definirMetronome(0); m.regler(0, MODE, 0);
        m.publierSequence(0, rangee(sens, {{0, 0, 1.f, 24, -1, 0.f}, {48, 0, 1.f, 24, -1, 0.f}})); m.demarrerLecture(false);
        auto t = ticksJoues(m, 200);
        VERIFIER(t == attendu[sens], "rangée de 3 pas, sens %d : %s", sens, texte(t).c_str());
    }
    // 3. Ratchet 4 : 4 coups régulièrement espacés
    { Moteur m; m.definir(0, clic()); m.definirMetronome(0); NoteSeq n{0, 0, 1.f, 48, -1, 0.f}; n.ratchet = 4;
      auto s = std::make_shared<Sequence>(); s->longueur = 96; s->notes = {n}; m.publierSequence(0, s); m.demarrerLecture(false);
      auto t = ticksJoues(m, 50);
      VERIFIER(t == std::vector<int>({0, 12, 24, 36}), "ratchet 4 : %s", texte(t).c_str()); }
    // 4. Probabilité 30 % : entre 20 et 40 % des coups
    { Moteur m; m.definir(0, clic()); m.definirMetronome(0); NoteSeq n{0, 0, 1.f, 24, -1, 0.f}; n.proba = 0.3f;
      auto s = std::make_shared<Sequence>(); s->longueur = 24; s->notes = {n}; m.publierSequence(0, s); m.demarrerLecture(false);
      int joue = (int)ticksJoues(m, 24 * 400).size();
      VERIFIER(joue > 80 && joue < 160, "probabilité 30 %% : %d coups sur 400", joue); }
    // 5. Nouveau projet : plus aucun son
    { Moteur m; for (int p = 0; p < 16; p++) m.definir(p, sonKit(p)); float b[2 * 256];
      for (int p = 0; p < 16; p++) m.jouer(p, 1.f); m.rendre(b, 64, 48000.f); m.toutVider(); double e = 0;
      for (int i = 0; i < 20; i++) { m.rendre(b, 64, 48000.f); for (float x : b) e += x * x; }
      m.jouer(0, 1.f); for (int i = 0; i < 20; i++) { m.rendre(b, 64, 48000.f); for (float x : b) e += x * x; }
      VERIFIER(e == 0.0, "après « nouveau projet » : énergie %.6f", e); }
    // 6. Les 24 moteurs Plaits sonnent, sans NaN ni dépassement
    { Moteur m; m.reglerSynth(1, S_SOURCE, 1); float b[2 * 256]; int muets = 0; float crete = 0;
      for (int eng = 0; eng < 24; eng++) {
          m.reglerSynth(1, S_MOTEUR, eng); m.jouer(64, 1.f, -1, -1, -12); double e = 0;
          for (int i = 0; i < 40; i++) { m.rendre(b, 256, 48000.f); for (float x : b) { e += x * x; crete = std::max(crete, std::fabs(x)); } }
          if (e < 1e-3 || std::isnan(e)) { ++muets; printf("        moteur %d muet ou NaN\n", eng); }
          m.relacher(64); for (int i = 0; i < 60; i++) m.rendre(b, 256, 48000.f);
      }
      VERIFIER(muets == 0 && crete <= 1.f, "24 moteurs Plaits : %d muets, crête %.3f", muets, crete); }
    // 7. Accord de 6 notes : pas de saturation
    { Moteur m; m.reglerSynth(1, S_SOURCE, 1); float b[2 * 256]; float crete = 0;
      for (float n : {0.f, 3.f, 7.f, 10.f, 14.f, 17.f}) m.jouer(64, 1.f, -1, -1, n);
      for (int i = 0; i < 100; i++) { m.rendre(b, 256, 48000.f); for (float x : b) crete = std::max(crete, std::fabs(x)); }
      VERIFIER(crete < 0.95f, "accord de 6 notes : crête %.3f", crete); }
    // 8. Acid 303 et Rings sonnent, en direct et en séquence
    for (int src : {2, 3}) {
        Moteur m; m.reglerSynth(1, S_SOURCE, src); m.definirMetronome(0); float b[2 * 256]; double e = 0, es = 0; float crete = 0;
        m.jouer(64, 1.f, -1, -1, -24); for (int i = 0; i < 100; i++) { m.rendre(b, 256, 48000.f); for (float x : b) e += x * x; }
        m.relacher(64);
        auto s = std::make_shared<Sequence>(); s->longueur = 384; for (int k = 0; k < 4; k++) s->notes.push_back({k * 96, 64, 1.f, 48, -1, (float)(k * 3 - 24)});
        m.publierSequence(0, s); m.demarrerLecture(false);
        for (int i = 0; i < 750; i++) { m.rendre(b, 256, 48000.f); for (float x : b) { es += x * x; crete = std::max(crete, std::fabs(x)); } }
        VERIFIER(e > 1.0 && es > 1.0 && !std::isnan(es) && crete <= 1.f, "%s : direct %.1f, séquence %.1f, crête %.3f", src == 2 ? "Acid 303" : "Rings", e, es, crete);
    }
    // 9. Arpégiateur : il joue, puis s'arrête au relâchement
    { Moteur m; m.reglerSynth(1, S_SOURCE, 1); float b[2 * 256];
      m.definirArp(true, 0, 24, 2, 0.5f); m.repeatDebut(0, 64, 1.f, 7); m.repeatDebut(1, 64, 1.f, 0); m.repeatDebut(2, 64, 1.f, 4);
      double e = 0; for (int i = 0; i < 200; i++) { m.rendre(b, 256, 48000.f); for (float x : b) e += x * x; }
      m.repeatFin(0); m.repeatFin(1); m.repeatFin(2); for (int i = 0; i < 400; i++) m.rendre(b, 256, 48000.f);
      VERIFIER(e > 1.0 && m.synth.voixActives() == 0, "arpège : énergie %.1f, voix après relâche %d", e, m.synth.voixActives()); }

    // 10. Rééchantillonnage au PLAY : attend la lecture, enregistre, s'arrête au STOP
    { Moteur m; m.definir(0, sonKit(0)); m.definirMetronome(0); float b[2 * 256];
      auto s = std::make_shared<Sequence>(); s->longueur = 96; s->notes = {{0, 0, 1.f, 24, -1, 0.f}}; m.publierSequence(0, s);
      m.resampleArmer(48000 * 5, true);
      for (int i = 0; i < 10; i++) m.rendre(b, 256, 48000.f);
      const int attente = m.resampleEtat();
      m.demarrerLecture(false); for (int i = 0; i < 100; i++) m.rendre(b, 256, 48000.f);
      const int pendant = m.resampleEtat();
      m.arreterLecture(); for (int i = 0; i < 4; i++) m.rendre(b, 256, 48000.f);
      const int apres = m.resampleEtat();
      auto d = m.resampleLire(); double e = 0; for (float x : d) e += x * x;
      VERIFIER(attente == 1 && pendant == 2 && apres == 3 && d.size() >= 2 * 25600 && e > 1.0 && m.resampleEtat() == 0,
               "rééchantillonnage : états %d %d %d, %d images, énergie %.1f", attente, pendant, apres, (int)d.size() / 2, e); }
    // 11. Retour d'entrée : le son écrit ressort, sans dépasser 1
    { Moteur m; float in[2 * 512]; for (float& x : in) x = 0.5f; float b[2 * 256]; m.monitorAudible.store(true);
      m.monitorEcrire(in, 512); m.rendre(b, 256, 48000.f); m.rendre(b, 256, 48000.f); float c = 0; for (float x : b) c = std::max(c, std::fabs(x));
      m.rendre(b, 256, 48000.f); float c2 = 0; for (float x : b) c2 = std::max(c2, std::fabs(x));
      VERIFIER(c > 0.3f && c <= 1.f && c2 < 1e-6f, "écoute de l'entrée : crête %.3f puis %.3f", c, c2); }

    // 12. Décompte : 8 clics à 120 BPM puis départ un temps après le dernier (4 s en tout)
    { Moteur m; float b[2 * 240]; m.decompte(8, 120.f); int clics = 0, fini = -1; bool avant = false;
      for (int i = 0; i < 1000 && fini < 0; i++) {
          m.rendre(b, 240, 48000.f); float c = 0; for (float x : b) c = std::max(c, std::fabs(x));
          const bool son = c > 0.05f; if (son && !avant) clics++; avant = son;
          if (m.decompteFini()) fini = i;
      }
      const float sec = (fini + 1) * 240 / 48000.f;
      VERIFIER(clics == 8 && sec > 3.95f && sec < 4.1f && m.decompteRestant() == 0, "décompte : %d clics, départ à %.2f s", clics, sec); }

    // 13. Nouveaux inserts : chaque effet sonne, reste fini et borné ; les effets à retard laissent une traîne
    { const char* noms[] = {"chorus", "flanger", "phaser", "délai", "bande", "plaque", "transitoires", "stéréo", "trémolo", "sidechain", "granulaire"};
      for (int type = INS_CHORUS; type <= INS_GRANULAIRE; ++type) {
          Moteur m; m.definir(0, sonKit(0)); m.definir(1, sonKit(1));
          const float p[6] = {0.5f, 0.5f, 0.5f, 0.6f, 0.5f, 0.7f};
          m.reglerInsert(0, 0, type, p);
          float b[2 * 256]; double e = 0, traine = 0; float crete = 0; bool nan = false;
          for (int i = 0; i < 750; i++) {
              if (i % 94 == 0 && i < 300) { m.jouer(0, 1.f); m.jouer(1, 1.f); }
              m.rendre(b, 256, 48000.f);
              for (float x : b) { if (std::isnan(x) || std::isinf(x)) nan = true; e += x * x; crete = std::max(crete, std::fabs(x)); if (i > 450) traine += x * x; }
          }
          const bool aTraine = type == INS_DELAI || type == INS_BANDE || type == INS_PLAQUE;
          VERIFIER(!nan && e > 0.5 && crete <= 1.f && (!aTraine || traine > 0.01), "insert %s : énergie %.1f, traîne %.3f, crête %.2f", noms[type - INS_CHORUS], e, traine, crete);
      } }

    // 13 bis. Effets Airwindows : réglages de départ de l'app puis tout à fond, changement d'effet pendant le son
    { const char* noms[NB_AW] = {"galactique", "chambre", "matrice", "infinie", "bande studio", "bande vintage", "console", "densité", "pression", "écrêteur"};
      const float dep[NB_AW][6] = {{.5f,.5f,.5f,1,.35f,0}, {.35f,.35f,.5f,.5f,.35f,0}, {1,.3f,.5f,.5f,.2f,.35f}, {1,.3f,.5f,.3f,0,0}, {.5f,.5f,.5f,.3f,.5f,1},
                                   {.5f,.562341f,.562341f,.3f,.5f,1}, {.1f,1,0,0,0,0}, {.4f,0,1,1,0,0}, {.4f,.2f,1,1,0,0}, {.3f,.5f,.5f,0,0,0}};
      for (int a = 0; a < NB_AW; ++a) for (int fond = 0; fond < 2; ++fond) {
          Moteur m; m.definir(0, sonKit(0)); m.definir(1, sonKit(1));
          float p[6]; for (int k = 0; k < 6; ++k) p[k] = fond ? 1.f : dep[a][k];
          if (fond && a == 9) p[3] = 0.f;  // mode d'écoute normal
          m.reglerInsert(0, 0, INS_AW + a, p);
          float b[2 * 256]; double e = 0, traine = 0; float crete = 0; bool nan = false;
          for (int i = 0; i < 750; i++) {
              if (i % 94 == 0 && i < 300) { m.jouer(0, 1.f); m.jouer(1, 1.f); }
              m.rendre(b, 256, 48000.f);
              for (float x : b) { if (!std::isfinite(x)) nan = true; e += x * x; crete = std::max(crete, std::fabs(x)); if (i > 450) traine += x * x; }
          }
          VERIFIER(!nan && e > 0.5 && crete <= 1.f && (a > 3 || fond || traine > 0.01), "%s (%s) : énergie %.1f, traîne %.3f, crête %.2f", noms[a], fond ? "à fond" : "départ", e, traine, crete);
      }
      Moteur m; m.definir(0, sonKit(0)); float b[2 * 256]; bool nan = false;
      for (int i = 0; i < 300; i++) { if (i % 5 == 0) { m.jouer(0, 1.f); m.reglerInsert(0, 0, i % 10 ? 0 : INS_AW + (i / 10) % NB_AW, dep[(i / 10) % NB_AW]); } m.rendre(b, 256, 48000.f); for (float x : b) nan |= !std::isfinite(x); }
      VERIFIER(!nan, "changements d'effet pendant le son"); }

    // 13 ter. Looper. 1 tick = 250 images à 120 BPM ; une mesure = 384 ticks = 96000 images
    { auto seq = [](std::vector<NoteSeq> n) { auto s = std::make_shared<Sequence>(); s->longueur = 384; s->notes = std::move(n); return s; };
      auto att = [](Moteur& m, int t) { float b[500]; for (int i = 0; i < t; i++) m.rendre(b, 250, 48000.f); };
      const NoteSeq n0{0, 0, 1.f, 12, -1, 0.f}, n96{96, 0, 1.f, 12, -1, 0.f};
      { Moteur m; m.definir(0, clic()); m.definirMetronome(2); m.publierSequence(0, seq({n0, n96})); m.demarrerLecture(false);
        att(m, 100); const bool ok = m.looperArmer(0, 1, false, 48000.f);  // armée en pleine mesure : part à la suivante
        att(m, 768); m.publierSequence(0, seq({})); m.definirMetronome(0); att(m, 284);  // 1152 : début de mesure, la séquence est vide
        auto t = ticksJoues(m, 400);
        VERIFIER(ok && t == std::vector<int>({0, 96, 384}), "looper : boucle calée, sans le métronome : %s", texte(t).c_str());
        // Couche ajoutée puis annulée, puis rétablie
        auto L0 = m.looper.lire(0); std::thread([&] { m.looper.dub(0, false); }).join(); att(m, 1); m.jouer(0, 1.f); att(m, 20); m.looper.commande(0, Looper::C_FIN_DUB); att(m, 20);
        auto L1 = m.looper.lire(0); bool a1 = m.looper.annuler(0); att(m, 1); auto L2 = m.looper.lire(0); bool a2 = m.looper.annuler(0); att(m, 1); auto L3 = m.looper.lire(0);
        VERIFIER(L0.size() == 2 * 96000 && L1 != L0 && a1 && L2 == L0 && a2 && L3 == L1, "looper : couche ajoutée, annulée, rétablie (%d images)", (int)L0.size() / 2);
        m.looper.annuler(0); att(m, 1); m.arreterLecture(); att(m, 4); auto s = ticksJoues(m, 400); m.demarrerLecture(false); auto r = ticksJoues(m, 400);
        VERIFIER(s.empty() && r == std::vector<int>({0, 96, 384}), "looper : STOP coupe, PLAY relance au début : %s", texte(r).c_str());
        Moteur x; x.copierDepuis(m); auto w = x.rendreHorsLigne(false, 1, 48000.f); double e = 0; for (auto v : w) e += std::abs(v);
        VERIFIER(e > 1000, "looper : présent dans l'export WAV");
        for (int k = 0; k < 384 * 200; k += 384) att(m, 384);
        auto d = ticksJoues(m, 384); VERIFIER(d == std::vector<int>({80, 368}), "looper : toujours calé après 200 mesures : %s", texte(d).c_str());
        std::thread v([&] { m.looper.vider(0); }); for (int k = 0; k < 200; k++) { att(m, 1); std::this_thread::sleep_for(std::chrono::microseconds(200)); } v.join();
        VERIFIER(ticksJoues(m, 400).empty(), "looper : boucle effacée, silence"); }
      { // Entrée audio en retard de 3000 images : la compensation remet le coup sur le temps ; départ après décompte
        Moteur m; m.looper.retard.store(3000 + 512); m.definirMetronome(0); const bool ok = m.looperArmer(1, 1, true, 48000.f);
        float in[500], b[500]; int64_t t = -1; int debut = -1; std::vector<int> joues;
        for (int i = 0; i < 1700; i++) {
            std::fill(in, in + 500, 0.f);
            const float et = m.looper.etats(48000.f)[8];
            if (debut < 0 && et == Looper::PRISE) debut = i - 1;  // la prise a commencé au bloc précédent
            if (debut >= 0 && i == debut + 96 + 12) in[0] = in[1] = 1.f;  // joué au temps 2 (24000 images), reçu 3000 images plus tard
            m.monitorEcrire(in, 250); m.rendre(b, 250, 48000.f);
            float c = 0; for (float x : b) c = std::max(c, std::fabs(x));
            if (debut >= 0 && i > debut + 384 && c > 0.2f) joues.push_back(i - debut);
        }
        (void)t; VERIFIER(ok && debut > 380 && joues.size() >= 1 && std::abs(joues[0] - 480) <= 2, "looper : décompte (%d ticks) puis entrée compensée : %s(attendu 480)", debut, texte(joues).c_str()); }
      { // Prise libre : la longueur est celle entre les deux appuis
        Moteur m; m.definir(0, clic()); m.looperArmer(2, 0, false, 48000.f); att(m, 1); m.jouer(0, 1.f); att(m, 199); m.looper.commande(2, Looper::C_FIN_PRISE); auto r = ticksJoues(m, 500);
        VERIFIER(m.looper.lire(2).size() == 2 * 50000 && r.size() == 3 && r[1] - r[0] == 200, "looper : prise libre : %s", texte(r).c_str()); }
    }

    // 14. Polysynthé analogique : accord de 4 notes, sans NaN ni saturation, voix libérées après le relâchement
    { Moteur m; m.reglerSynth(1, S_SOURCE, 4); m.reglerSynth(1, S_A_RESO, 0.9f); m.reglerSynth(1, S_A_UNI, 0.6f); m.reglerSynth(1, S_A_SUB, 0.5f);
      float b[2 * 256]; double e = 0; float crete = 0; bool nan = false;
      for (float n : {0.f, 4.f, 7.f, 11.f}) m.jouer(64, 1.f, -1, -1, n);
      for (int i = 0; i < 200; i++) { m.rendre(b, 256, 48000.f); for (float x : b) { nan |= std::isnan(x); e += x * x; crete = std::max(crete, std::fabs(x)); } }
      const int pendant = m.synth.voixActives();
      m.relacher(64); for (int i = 0; i < 600; i++) m.rendre(b, 256, 48000.f);
      VERIFIER(!nan && e > 10.0 && crete < 1.f && pendant == 4 && m.synth.voixActives() == 0, "analogique : énergie %.1f, crête %.3f, voix %d puis %d", e, crete, pendant, m.synth.voixActives()); }

    // 15. Rendu d'une track seule (export MPC) : longueur exacte d'une boucle, les autres tracks muettes
    { Moteur m; m.definir(0, sonKit(0)); m.definir(64, sonKit(1));
      auto s = std::make_shared<Sequence>(); s->longueur = 384; s->bpm = 120.f; s->notes = {{0, 0, 1.f, 24, -1, 0.f}, {96, 64, 1.f, 24, -1, 0.f}};
      m.publierSequence(0, s);
      auto a = m.rendreTrack(0, 0, 48000.f);
      Moteur m2; m2.definir(0, sonKit(0)); m2.publierSequence(0, s);
      auto b = m2.rendreTrack(0, 1, 48000.f);
      double ea = 0, eb = 0; for (auto x : a) ea += std::fabs((double)x); for (auto x : b) eb += std::fabs((double)x);
      VERIFIER(a.size() == 2 * 96000 && ea > 1000 && eb == 0, "rendu d'une track : %d images, track jouée %.0f, track vide %.0f", (int)a.size() / 2, ea, eb); }

    printf("\n%s (%d échec%s)\n", echecs ? "TESTS DU MOTEUR EN ÉCHEC" : "Tous les tests du moteur passent", echecs, echecs > 1 ? "s" : "");
    return echecs ? 1 : 0;
}
