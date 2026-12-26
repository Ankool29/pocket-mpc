package com.ankool29.pocketmpc.audio

/** Pont vers le moteur audio C++ (Oboe). Pads numérotés 0..63 (banque * 16 + pad). */
object Moteur {
    init {
        System.loadLibrary("pocketmpc")
    }

    // Réglages d'un pad
    const val DEBUT = 0
    const val FIN = 1
    const val VOLUME = 2
    const val PAN = 3
    const val ACCORD = 4
    const val MODE = 5 // 0 = One-shot, 1 = Note-on, 2 = Toggle
    const val FILTRE = 6 // 0..1, 1 = ouvert
    const val RESO = 7
    const val ENV_REV = 8 // envoi vers la réverbe
    const val ENV_DEL = 9 // envoi vers le délai
    const val INVERSE = 10 // lecture à l'envers (0/1)
    const val GROUPE = 11 // groupe mute, 0 = aucun
    const val POLY = 12 // 0 poly, 1 mono
    const val ATT = 13 // enveloppe de volume (secondes)
    const val DEC = 14
    const val SUS = 15 // 0..1
    const val REL = 16
    const val FIN_ACCORD = 17 // centièmes de demi-ton
    const val MUTE = 18 // Pad Mixer (0/1)
    const val SOLO = 19
    const val BOUCLE = 20
    const val DEBUT_BOUCLE = 21
    const val MODE_COUCHES = 22 // 0 simultané, 1 vélocité, 2 cycle, 3 aléatoire
    const val SIM1 = 23 // SIM1..SIM4 : pad de la track + 1 (0 = aucun)
    const val VMIN0 = 27
    const val VMAX0 = 28
    const val COUCHE_BASE = 29 // couche c (1..3) : COUCHE_BASE + 4 * (c - 1) + (0 volume, 1 accord, 2 vél. min, 3 vél. max)
    const val NB_PARAMS = 41
    fun paramCouche(c: Int, k: Int) = COUCHE_BASE + 4 * (c - 1) + k

    // Effets généraux
    const val FX_REV_TAILLE = 0
    const val FX_REV_AMORTI = 1
    const val FX_DEL_TICKS = 2
    const val FX_DEL_RETOUR = 3
    const val FX_VOLUME = 4

    external fun demarrer(): Boolean
    external fun arreter()
    external fun latenceMs(): Float

    external fun jouer(pad: Int, velocite: Float)
    external fun jouerAccord(pad: Int, velocite: Float, accord: Float)
    external fun jouerTranche(pad: Int, velocite: Float, debut: Float, fin: Float)
    external fun relacher(pad: Int)
    external fun toutCouper()

    /** [donnees] : stéréo entrelacée G D G D... */
    external fun charger(pad: Int, donnees: FloatArray, frequence: Float)
    external fun chargerSonKit(pad: Int, indice: Int)
    /** Couche [c] (0..2) en plus du son du pad. */
    external fun chargerCouche(pad: Int, c: Int, donnees: FloatArray, frequence: Float)
    external fun viderCouche(pad: Int, c: Int)
    /** Pré-écoute d'un son du Browser, hors des tracks. */
    external fun ecouter(donnees: FloatArray, frequence: Float)
    external fun arreterEcoute()
    /** Rééchantillonnage de la sortie : armer (tout de suite ou au PLAY), arrêter, état [état, images, fréquence, crête], lire. */
    external fun resampleArmer(secondes: Int, auPlay: Boolean)
    external fun resampleStop()
    /** Décompte du Sampler : [temps] clics au tempo [bpm] (0 = annuler), temps restants, départ atteint. */
    external fun decompte(temps: Int, bpm: Float)
    external fun decompteRestant(): Int
    external fun decompteFini(): Boolean

    // Looper : 4 boucles. États : 8 valeurs par boucle (état, position 0..1, secondes, mesures, version, annulable, écriture, tempo de la prise).
    const val BOUCLE_VIDE = 0
    const val BOUCLE_ARMEE = 1
    const val BOUCLE_PRISE = 2
    const val BOUCLE_LECTURE = 3
    const val BOUCLE_DUB = 4
    const val BOUCLE_ARRET = 5
    const val BOUCLE_PAUSE = 6 // repart au PLAY
    const val CMD_FIN_PRISE = 2
    const val CMD_JOUER = 3
    const val CMD_ARRETER = 4
    const val CMD_FIN_DUB = 6
    external fun looperArmer(i: Int, mesures: Int, entree: Boolean): Boolean
    /** Peut attendre la fin d'une écriture : à appeler hors du fil d'interface (comme looperAnnuler, looperVider et looperCharger). */
    external fun looperDub(i: Int, entree: Boolean): Boolean
    external fun looperAnnuler(i: Int): Boolean
    external fun looperCommande(i: Int, commande: Int)
    external fun looperVider(i: Int)
    external fun looperVolume(i: Int, v: Float)
    external fun looperRetard(ms: Float)
    external fun looperEtats(): FloatArray
    external fun looperApercu(i: Int, n: Int): FloatArray
    external fun looperLire(i: Int): FloatArray
    external fun looperCharger(i: Int, donnees: FloatArray, mesures: Int, bpm: Float, joue: Boolean)
    /** Entendre l'entrée audio (sinon elle ne sert qu'au looper). */
    external fun monitorAudible(oui: Boolean)
    external fun resampleEtat(): FloatArray
    external fun resampleLire(): FloatArray
    /** Retour d'entrée : son stéréo entrelacé envoyé vers la sortie. */
    external fun monitor(donnees: FloatArray, images: Int)
    external fun copier(src: Int, dst: Int, debut: Float, fin: Float)
    external fun vider(pad: Int)

    external fun regler(pad: Int, param: Int, valeur: Float)
    external fun lire(pad: Int, param: Int): Float
    external fun duree(pad: Int): Float
    external fun apercu(pad: Int, n: Int): FloatArray
    /** Comme [apercu], entre les fractions [de] et [a] du son (zoom). */
    external fun apercuPlage(pad: Int, n: Int, de: Float, a: Float): FloatArray
    external fun enveloppe(pad: Int, n: Int): FloatArray

    // Séquences et Song
    external fun publierSequence(
        index: Int, ticks: IntArray, pads: IntArray, velocites: FloatArray, longueurs: IntArray,
        sauts: LongArray, accords: FloatArray, longueur: Int, bpm: Float, swingUnite: Int, swing: Int,
        longueursTracks: IntArray, // en ticks, 0 = la track suit la séquence
        probas: FloatArray, ratchets: IntArray,
        lignes: IntArray, // (pad, pas, nombre de pas, sens) par rangée du séquenceur pas à pas
    )
    external fun publierSong(sequences: IntArray, repetitions: IntArray)
    external fun definirModeSong(actif: Boolean)
    /** 0 : fin de boucle, 1 : mesure suivante, 2 : tout de suite. */
    external fun definirChangement(mode: Int)
    external fun definirBoucleSong(etape: Int)
    external fun choisirSequence(index: Int)
    external fun demarrerLecture(decompte: Boolean)
    external fun arreterLecture()
    external fun definirEnregistrement(actif: Boolean)
    /** 0 : non, 1 : pendant REC et le décompte, 2 : toujours */
    external fun definirMetronome(mode: Int)
    /** [tick dans la boucle (négatif pendant le décompte), tour, lecture 0/1, séquence jouée, étape du Song, ticks depuis PLAY] */
    external fun position(): LongArray
    /** 7 valeurs par frappe : tick, pad, vélocité x 1000 (-1000 au relâchement), tour, accord x 100, exacte, séquence */
    external fun lireEnregistrements(): LongArray

    // Note Repeat et effets
    external fun definirRepeat(grille: Int)
    external fun repeatDebut(voie: Int, pad: Int, velocite: Float, accord: Float)
    external fun repeatFin(voie: Int)
    external fun reglerFx(index: Int, valeur: Float)

    // Tracks : pads de la track t = t * 64 .. t * 64 + 63
    const val NB_TRACKS = 8
    const val PADS_PAR_TRACK = 64
    /** Gain effectif de la track (volume, mute et solo appliqués). */
    external fun reglerTrack(track: Int, gain: Float)
    /** Insert [slot] (0..3) de la track : type (0 aucun, 1 filtre, 2 EQ, 3 compresseur, 4 saturation, 5 bitcrusher), 4 paramètres 0..1. */
    external fun reglerInsert(track: Int, slot: Int, type: Int, p: FloatArray)
    /** Relâche une note précise (synthé keygroup). */
    external fun relacherAccord(pad: Int, accord: Float)
    /** Vide tous les pads et remet leurs réglages par défaut (changement de projet). */
    external fun toutVider()
    /** Arpégiateur sur les notes tenues : mode 0 montant, 1 descendant, 2 aller-retour, 3 aléatoire, 4 ordre joué. */
    external fun definirArp(actif: Boolean, mode: Int, grille: Int, octaves: Int, duree: Float)
    /** Réglage [k] (voir Synthe) du synthé Plaits de la track. */
    external fun reglerSynth(track: Int, k: Int, v: Float)
    external fun reglerTrackMix(track: Int, pan: Float, rev: Float, del: Float)
    /** Vélocité de la track (1 = 100 %). */
    external fun reglerVelociteTrack(track: Int, velocite: Float)
    /** Indique au moteur si un pad de la track est en solo. */
    external fun reglerSoloPads(track: Int, actif: Boolean)
    /** Crête des 64 pads de la track depuis le dernier appel. */
    external fun niveauxPads(track: Int): FloatArray
    /** Crête de chaque track depuis le dernier appel (vumètres). */
    external fun niveaux(): FloatArray

    // Export WAV 48 kHz 16 bits (le descripteur est fermé par le moteur)
    external fun exporterWav(fd: Int, song: Boolean, tours: Int): Boolean
    external fun exporterPad(fd: Int, pad: Int): Boolean
    /** Une track seule sur une boucle de la séquence [seq] (export vers la MPC). */
    external fun exporterTrack(fd: Int, seq: Int, track: Int): Boolean
}
