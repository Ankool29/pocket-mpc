package com.ankool29.pocketmpc.modele

/** Un coup dans la séquence. [sauterTour] : tour de boucle où la note ne doit pas rejouer (elle vient d'être jouée en direct). */
data class Note(val tick: Int, val pad: Int, val velocite: Float, var longueur: Int = 0, val sauterTour: Long = -1)

object Quantif {
    const val PPQN = 96
    const val TICKS_MESURE = 4 * PPQN
    const val PAS = PPQN / 4 // double croche
    val GRILLES = listOf(0 to "Off", 48 to "1/8", 32 to "1/8T", 24 to "1/16", 16 to "1/16T", 12 to "1/32")

    /** Arrondit [pos] (en ticks) à la grille. [swing] 50..75 % retarde les contretemps des grilles 1/8 et 1/16, comme sur la MPC. */
    fun quantifier(pos: Long, grille: Int, swing: Int): Long {
        if (grille <= 0) return pos
        val idx = Math.floorDiv(pos + grille / 2, grille.toLong())
        if (swing > 50 && (grille == 48 || grille == 24) && Math.floorMod(idx, 2L) == 1L) {
            return (idx - 1) * grille + 2L * grille * swing / 100
        }
        return idx * grille
    }
}

/** Séquence en boucle et ses réglages. Sans dépendance Android (testable). */
class Sequenceur {
    var bpm = 120f
    var mesures = 2
    var grille = 24
    var swing = 50
    var metronome = true
    var decompte = false
    val notes = mutableListOf<Note>()
    val longueur get() = mesures * Quantif.TICKS_MESURE

    private val ouvertes = HashMap<Int, Pair<Note, Long>>() // pad -> (note, début absolu)

    /**
     * Frappe jouée en direct pendant l'enregistrement.
     * [tickBrut] et [tour] : position de la tête de lecture ; [decalage] : latence (en ticks) à retrancher.
     */
    fun ajouterFrappe(tickBrut: Int, tour: Long, pad: Int, velocite: Float, decalage: Int = 0): Note {
        val l = longueur.toLong()
        val tete = tour * l + tickBrut
        val reel = tete - decalage
        val q = Quantif.quantifier(reel, grille, swing)
        // Si la note tombe plus loin que la tête de lecture, elle a déjà été entendue en direct :
        // on ne la rejoue pas à ce tour-là.
        val note = Note(Math.floorMod(q, l).toInt(), pad, velocite, 0, if (q > tete) Math.floorDiv(q, l) else -1)
        notes.add(note)
        ouvertes[pad] = note to reel
        return note
    }

    /** Relâchement du pad : fixe la durée de la note (utile en mode Note-on). */
    fun relacher(tickBrut: Int, tour: Long, pad: Int, decalage: Int = 0) {
        val (note, debut) = ouvertes.remove(pad) ?: return
        note.longueur = maxOf(1L, tour * longueur + tickBrut - decalage - debut).toInt()
    }

    fun tickDuPas(pas: Int): Int = Quantif.quantifier(pas.toLong() * Quantif.PAS, Quantif.PAS, swing).toInt()

    private fun dansLePas(note: Note, pad: Int, pas: Int): Boolean {
        val t = pas * Quantif.PAS
        return note.pad == pad && note.tick in (t - 11)..(t + 12)
    }

    fun pasActif(pad: Int, pas: Int) = notes.any { dansLePas(it, pad, pas) }

    /** Ajoute ou retire un coup au pas [pas] (double croche). Renvoie vrai si un coup a été ajouté. */
    fun basculerPas(pad: Int, pas: Int, velocite: Float = 0.8f): Boolean {
        if (notes.removeAll { dansLePas(it, pad, pas) }) return false
        notes.add(Note(tickDuPas(pas), pad, velocite, Quantif.PAS))
        return true
    }

    fun quantifierTout() {
        val l = longueur.toLong()
        val q = notes.map { it.copy(tick = Math.floorMod(Quantif.quantifier(it.tick.toLong(), grille, swing), l).toInt(), sauterTour = -1) }
        notes.clear()
        notes.addAll(q)
    }

    fun effacerPad(pad: Int) { notes.removeAll { it.pad == pad } }

    fun effacerTout() { notes.clear() }
}
