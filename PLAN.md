# Plan de Pocket MPC

Cahier des charges de l'app, établi d'après le manuel **MPC Standalone OS v3.11** (pages citées entre parenthèses).
On garde la logique et les noms de la MPC, mais chaque écran est adapté au téléphone : utilisable au doigt,
textes lisibles, une chose à la fois. On ne copie pas ce qui n'a pas de sens sur un téléphone.

Légende : ✅ fait · 🟡 partiel ou provisoire · ⬜ à faire · ✖ hors périmètre

## Identité graphique

L'utilisateur a une vraie MPC One+ : l'app doit lui ressembler visuellement, pour s'y retrouver d'un coup d'œil.
Repères tirés des captures du manuel :
- fond gris anthracite, panneaux gris un peu plus clairs, peu de bords ;
- barre d'en-tête rouge cramoisi en haut des pages d'édition (programme, pad, réglages) ;
- petites étiquettes grises en MAJUSCULES au-dessus de chaque valeur, valeurs en grand, en turquoise (cyan) ;
- onglets en bas de l'écran (MASTER, SAMPLES, …), l'onglet actif souligné de rouge ;
- forme d'onde jaune (Main Mode) ou turquoise, marqueurs S vert et E rouge ;
- boutons rectangulaires sombres, bouton actif rouge ; pads gris qui s'allument en couleur.
Tout nouvel écran suit ces règles.

## Structure

- **Projet** : 8 séquences (avec leur nom, tempo, longueur, quantification, swing), un Song, 8 tracks.
- **Track** : drum kit (64 pads, 4 banques) ou keygroup (pour les futurs moteurs de synthèse).
  Volume, mute, solo, rec arm, vélocité, longueur propre.
- **Page principale** (Main Mode) et **pages secondaires** ouvertes par des boutons, avec retour (←, ou le geste retour).
- Le pad choisi apparaît en haut des pages qui travaillent sur un pad, avec un menu de tous les pads et une pré-écoute.

## Écrans de la MPC et leur équivalent

| Mode de la MPC | Dans Pocket MPC | État | Ce qu'on garde / simplifie |
|---|---|---|---|
| Main Mode (111) | Page principale | ✅ | Compteur, TC, métronome, séquence (longueur, édition), track (pad, forme d'onde, vélocité, longueur, ligne de temps), fader + vumètre, Mute/Solo/Rec, transport. Pas d'automation ni de monitoring MIDI. |
| Mixer Strips (136) | Fader + vumètre de la page principale | ✅ | Tranche de la track active seulement. |
| Browser (139) | Page **Browser** (depuis Pad Edit → Charger) | ✅ | Parcourir un dossier du téléphone, pré-écoute d'une touche, assigner au pad choisi, dossiers favoris. |
| Track Mixer (143) | Page **Mixer** (bouton MIXER) | ✅ | Une tranche par track : balance, volume + vumètre, M/S/REC, envois réverbe et délai ; tranche MASTER. |
| Pad Mixer (148) | Page **Pad Mix** | ✅ | Tranches par pad : fader + vumètre, pan, M/S, envois, filtre. |
| Sounds (152) | — | ✖ | Presets de plugins. |
| XYFX (154) | Page **XYFX** (depuis FX) | 🎁 bonus | Pad XY plein écran sur deux paramètres d'effet, retour au relâchement. |
| Arrange (157) | Remplacé par **Song** | 🟡 | Song simple (séquences × répétitions), écran dans Séq. / Song. |
| List Edit (189) | — | ✖ | Remplacé par l'éditeur en grille. |
| Track Edit Mode (195) | Page **Pad Edit** | ✅ | Son, début/fin avec zoom, accord fin, inversé, One-shot/Note-on/Toggle, mono/poly, groupes mute, enveloppe, boucle, 4 couches (simultané, vélocité, cycle, aléatoire), lecture simultanée de 4 pads. |
| Grid View (édition des notes) | Page **Grille** (depuis la ligne de temps) | ✅ | Crayon et sélection, déplacer (aimanté sur TC), zoom, piste de vélocité, quantifier, annuler. Pas encore : durée des notes au doigt, copier-coller. |
| Mod Matrix (254), LFO (259) | Page **Mod** façon OXI E16 | ✅ | 12 pages de 16 encodeurs, jusqu à 4 cibles par encodeur (pad, track, insert, général) avec plage min/max, couleur d anneau, clic (défaut, bascule, réglage fin), automation enregistrée dans la séquence. Plus tard : LFO, morphing entre deux jeux de valeurs. |
| Track Mute (267) | Page **Mute** (bouton MUTE de la page principale) | ✅ | Grille des tracks, mode Mute ou Solo, « À la mesure », tout rétablir. |
| Pad Mute (271) | Page **Mute**, onglet Pads | ✅ | Même chose pour les pads de la track. |
| Sample Edit (278), Trim (281) | Pad Edit, onglet Son | 🟡 | Début/fin faits. Traitements à faire plus tard : normaliser, fondu, silence, extraire. |
| Chop (292) | Page **Chop** | ✅ | Attaques, régions, manuel, vers une banque. |
| Pad Mode (303) | Page **Pads**, option keygroup | ✅ | Gammes, tonique, accords sur un pad, arpégiateur. |
| Next Sequence (329) | Page **Séq. / Song**, onglet Séquences | ✅ | Grille des 8 séquences, enchaînement en fin de boucle, à la mesure ou tout de suite. |
| Song (339) | Page **Séq. / Song**, onglet Song | ✅ | Étapes (séquence × passages), réordonner, boucle sur une étape, étape en cours affichée. |
| Live Control, MIDI Control, Key Ranges, Pad Color, Clip Matrix (333–505) | — | ✖ | Lié au matériel ou au live avancé. |
| Effets (inserts et envois) | Page **FX** (onglets Inserts / Général) | ✅ | 4 inserts par track (filtre, EQ 3 bandes, compresseur, saturation, bitcrusher), ordre réglable ; réverbe et délai communs en envoi. |
| Keygroup (synthé) | Page **Synth** (bouton SYNTH quand la track active est un keygroup) | ✅ | Plaits (Mutable Instruments, MIT) : 24 moteurs, Harmoniques / Timbre / Morph, LPG ou ADSR, 8 voix poly ou mono, OUT/AUX, vélocité → timbre ; gammes et tonique sur les pads ; relâchement note par note. |
| Sampler (enregistrement) | Page **Sampler** | ✅ | Depuis Pad Edit : entrée micro ou USB, vumètre, seuil avec pré-roulement ou départ immédiat, durée max, normaliser, couper le silence final, écouter puis garder dans le pad. Ajouts : gain d'entrée, stéréo/gauche/droite, écoute de l'entrée, rééchantillonnage de la sortie (tout de suite ou au PLAY), rognage à la main, fondus, inverser, « Garder + Chop ». |
| Q-Links | Remplacés par la page **Mod** (E16) | ✖ | Les 16 encodeurs assignables les remplacent. |
| DrumSynth (452) et instruments | Tracks **keygroup** | ✅ | Moteurs de synthèse libres : Plaits, Open303, msfa (DX7). Voir la liste dans la mémoire du projet. |
| Pages propres à l'app | Tempo, Édit (track) | ✅ / 🟡 | Tempo : BPM, tap, quantification, swing, longueur, métronome. Édit : nom et type de la track. |
| Export | Page FX | ✅ | WAV de la séquence, du Song, des pads. Kits .xpm pour la MPC : plus tard (il faut un fichier .xpm d'exemple). |

## Ordre de réalisation

1. ~~Browser~~ (fait).
2. ~~Mute~~ (fait).
3. ~~Séquences et Song~~ (fait).
4. ~~Grille~~ (fait).
5. ~~Mixer~~ (fait).
6. ~~FX par track~~ et ~~Pad Edit priorité 2~~ (faits).
7. ~~Mod (E16)~~ (fait).
8. ~~Sampler~~ (fait).
9. ~~Keygroups~~ (fait) : synthé Plaits (24 moteurs, 8 voix), gammes, accords sur un pad, arpégiateur, moteurs TB-303 (Open303) et Rings. Reste : Clouds en effet, Elements.
10. Kits **.xpm**.

## Bonus (si l'envie vient)

- **XYFX** : pavé tactile qui pilote deux paramètres d'effet en direct.
- **Fonctions E16 de la page Mod** (déjà faites en web dans `Ankool29/midi-controleur`, mode E16, à reprendre) :
  - **Snapshot Morph** : un encodeur fait passer un groupe d'encodeurs d'un jeu de valeurs A à un jeu B.
  - **Random** : valeurs aléatoires sur les encodeurs choisis, avec un temps de fondu.
  - **Looper par encodeur** (Capture / Playback) : chaque encodeur boucle son mouvement, sans synchro, synchro libre ou synchro fixe sur le tempo, lissage Wrap ou Tail.
  - **Swap** : un encodeur échange ses deux destinations.
  - **Groupes** meneur / suiveurs, **Store** et **presets** (16 par scène), **scènes**.
  - **LFO** comme source de modulation.

Chaque étape : lire les pages du manuel, proposer une liste de priorités, valider avec l'utilisateur, construire,
puis mettre à jour ce tableau.


## Audit du 18 décembre 2026

Fait (lot fiabilité) :
- Sauvegarde sûre : écriture dans un fichier temporaire puis renommage, copie de secours `projet.json.bak`. Un projet illisible n'est plus écrasé : on reprend la copie de secours, le fichier abîmé est gardé à côté, et aucun son n'est supprimé.
- Sauvegarde automatique toutes les 30 s, écrite hors du fil d'interface.
- Automation Mod rejouée à chaque image (120 par seconde) au lieu de toutes les 25 ms. Reste possible plus tard : la rejouer dans le moteur audio.
- File d'événements agrandie (4 096) ; si elle est pleine, l'envoi attend au lieu de perdre la note.
- Tests du moteur C++ dans `tests-moteur/`, lancés par GitHub avant l'APK.
- `Application.kt` découpé en un fichier par groupe de pages dans `ui/`.

Futures améliorations (par ordre proposé) :
1. MIDI USB : horloge avec l'OXI One, notes en entrée, sortie vers le Bluebox.
2. ~~Export vers la MPC~~ (fait : projet .xpj + [ProjectData], kit .xpm XML) — à valider sur la MPC One+.
3. Export MIDI d'une séquence.
4. Traitements de sample : normaliser, fondus, inverser, silence, étirement temporel.
5. ~~Rééchantillonnage de la sortie dans un pad~~ (fait).
6. ~~Clouds en effet~~ (fait, insert Granulaire) ; Elements, moteur DX7 (msfa).
7. Indicateur de charge du processeur.
8. Swing par track, courbe de vélocité, couleurs de pads.
9. ~~Fonctions bonus de l'E16~~ (fait : LFO, Snapshot Morph, ALÉA, looper, presets, groupes, échange).
10. Historique des 5 dernières sauvegardes.

## Effets (18 décembre 2026)
Inserts ajoutés (6 réglages max, mémoire allouée par le fil d'interface) : Chorus, Flanger, Phaser, Délai tempo (divisions, ping-pong), Délai bande (wow & flutter, saturation), Réverbe plaque (Dattorro, shimmer +1 octave), Transitoires, Stéréo (largeur, graves mono), Trémolo / Auto-pan (synchro tempo), Sidechain (clé = une autre track), Granulaire (Clouds, MIT).

## Polysynthé analogique (18 décembre 2026)
Source « Analogique » des tracks keygroup (code maison) : 8 voix, 2 oscillateurs (triangle, scie, impulsion avec largeur), octave et désaccord de l'osc 2, sub, bruit, unisson (3 copies), filtre en échelle 24 dB (TPT, entrée saturée, drive), enveloppe de filtre et de volume ADSR, LFO (hauteur, filtre, largeur), glide, mono/poly avec legato, chorus stéréo par track. Façade à boutons rotatifs.

## Export MPC (19 décembre 2026)
Modèle tiré d'un vrai projet MPC 3.11 (assets/mpc/modele.json.gz : en-tête « ACVS », JSON compressé gzip, 960 pulsations par noire).
- Projet : tracks drum → programmes de batterie 128 pads (sons des pads rendus avec leurs réglages) + notes (note = noteForPad, vélocité, durée, probabilité, ratchet) ; tracks keygroup → pistes audio, rendu d'une track seule sur la 2e boucle de chaque séquence. Limites : rangées OXI de longueurs différentes, Song, effets d'insert des tracks drum (rendus dans les sons des pads seulement pour les envois), automations.
- Kit : .xpm XML (format MPC 2.x, relu par la MPC 3.x) + WAV dans le même dossier.

## Effets Airwindows (26 décembre 2026)
Dix inserts de plus, code de Chris Johnson (MIT) dans `tiers/airwindows/` : Galactic, Chamber, MatrixVerb, Infinity, ToTape6, IronOxide5, Mackity, Density, Pressure4, ADClip7. `audioeffectx.h` est une liaison écrite pour ce projet. Pour en ajouter un : dossier + `aw_<Nom>.cc`, une ligne dans `AwIns::desc`, puis noms, réglages, départs et textes dans `Inserts` (Kotlin), dans le même ordre.
Le dépôt MusicTribeOpenSource/0700-AAM est sous AGPL-3.0 : ne rien copier de son code propre. Idées à réécrire : looper audio, édition de samples (couper, copier, extraire, silence de zone, gain, mono).

## Looper (26 décembre 2026)
Page LOOPER (menu ☰, Sons) et `cpp/looper.h` : 4 boucles stéréo, 1/2/4/8 mesures ou libre (60 s au plus), source app (avant volume général, sans boucles ni métronome) ou entrée audio avec retard compensé. Prise calée sur la mesure suivante, ou après une mesure de décompte si rien ne tourne. Couches avec annuler/rétablir, STOP coupe, PLAY relance au début. Sauvé dans le projet, présent dans l'export WAV, absent de l'export MPC (copier la boucle dans un pad). Pas d'étirement au changement de tempo.
