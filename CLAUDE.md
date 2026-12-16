# Pocket MPC

Logiciel Android qui reprend les grandes idées de l'Akai MPC One+ (pads, sampler, chop, séquenceur).
L'utilisateur n'a que son téléphone (Samsung Galaxy S25 Ultra) : pas de PC, tout est construit par GitHub Actions.

## Technique
- Kotlin + Jetpack Compose pour l'interface (`app/src/main/java/com/ankool29/pocketmpc/`).
- Moteur audio C++ avec Oboe (`app/src/main/cpp/`) : 64 pads (4 banques x 16), 32 voix.
  Le fil d'interface envoie des événements par une file ; le fil audio ne prend jamais de verrou et n'alloue rien.
- Logique testable sans Android dans `modele/` (ex. `Decoupe.kt`), tests JVM dans `app/src/test/`.
- Projet sauvegardé dans le stockage de l'app (`projet.json` + sons décodés en `.f32`).
- APK : `.github/workflows/apk.yml`, lien stable
  https://github.com/Ankool29/pocket-mpc/releases/download/latest/pocket-mpc.apk
- Clé de signature fixe `app/debug.keystore` : ne pas la changer (sinon désinstallation et perte du projet).

## Règles
- Textes de l'app et commentaires en français.
- Les tests passent avant l'APK. Ne lire que les lignes utiles des logs de CI.
- Rien n'est testé sur un vrai téléphone par Claude : le dire à l'utilisateur.

## Étapes
1. Pads et sampler : 16 pads multitouch, 4 banques, vélocité, chargement de sons, début/fin, volume, pan, accord, chop. (fait)
2. Séquenceur : enregistrement live (latence compensée) et pas à pas, Timing Correct, swing, métronome, décompte. (fait)
3. Note Repeat (synchronisé, swing, enregistré pile sur la grille) et 16 Levels (vélocité, accord). (fait)
4. 8 séquences + Song, filtre par pad, réverbe Freeverb et délai en envoi, 4 Q-Links, export WAV (séquence, Song, pads d une banque). (en cours) Reste : kits .xpm pour la MPC (format à vérifier).
