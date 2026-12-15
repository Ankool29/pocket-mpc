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
}
