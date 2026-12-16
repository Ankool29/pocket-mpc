package com.ankool29.pocketmpc.audio

/** Pont vers le moteur audio C++ (Oboe). Pads numérotés 0..63 (banque * 16 + pad). */
object Moteur {
    init {
        System.loadLibrary("pocketmpc")
    }

    const val DEBUT = 0
    const val FIN = 1
    const val VOLUME = 2
    const val PAN = 3
    const val ACCORD = 4
    const val MODE = 5 // 0 = One-shot, 1 = Note-on

    external fun demarrer(): Boolean
    external fun arreter()
    external fun latenceMs(): Float

    external fun jouer(pad: Int, velocite: Float)
    external fun jouerTranche(pad: Int, velocite: Float, debut: Float, fin: Float)
    external fun relacher(pad: Int)
    external fun toutCouper()

    /** [donnees] : stéréo entrelacée G D G D... */
    external fun charger(pad: Int, donnees: FloatArray, frequence: Float)
    external fun chargerSonKit(pad: Int, indice: Int)
    external fun copier(src: Int, dst: Int, debut: Float, fin: Float)
    external fun vider(pad: Int)

    external fun regler(pad: Int, param: Int, valeur: Float)
    external fun lire(pad: Int, param: Int): Float
    external fun duree(pad: Int): Float
    external fun apercu(pad: Int, n: Int): FloatArray
    external fun enveloppe(pad: Int, n: Int): FloatArray

    // Séquenceur
    external fun publierSequence(ticks: IntArray, pads: IntArray, velocites: FloatArray, longueurs: IntArray, sauts: LongArray, accords: FloatArray, longueur: Int)
    external fun definirSwing(unite: Int, pourcent: Int)

    // Note Repeat et 16 Levels
    external fun jouerAccord(pad: Int, velocite: Float, accord: Float)
    external fun definirRepeat(grille: Int)
    external fun repeatDebut(voie: Int, pad: Int, velocite: Float, accord: Float)
    external fun repeatFin(voie: Int)
    external fun demarrerLecture(decompte: Boolean)
    external fun arreterLecture()
    external fun definirTempo(bpm: Float)
    external fun definirEnregistrement(actif: Boolean)
    external fun definirMetronome(actif: Boolean)
    /** [tick dans la boucle (négatif pendant le décompte), tour, lecture 0/1] */
    external fun position(): LongArray
    /** 6 valeurs par frappe : tick, pad, vélocité x 1000 (-1000 au relâchement), tour, accord x 100, exacte (Note Repeat) */
    external fun lireEnregistrements(): LongArray
}
