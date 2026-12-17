package com.ankool29.pocketmpc.modele

import kotlin.math.abs

/** Un coup dans la séquence. [sauterTour] : tour de boucle où la note ne doit pas rejouer (elle vient d'être jouée en direct). */
data class Note(
    val tick: Int, val pad: Int, val velocite: Float, var longueur: Int = 0, val sauterTour: Long = -1, val accord: Float = 0f,
    val proba: Float = 1f, // chance de jouer (séquenceur pas à pas)
    val ratchet: Int = 1, // coups rapides dans la durée
)

/** Rangée du séquenceur pas à pas : [pas] en ticks, [n] pas, [sens] 0 avant, 1 arrière, 2 aller-retour, 3 aléatoire. */
data class Ligne(val pas: Int = 24, val n: Int = 16, val sens: Int = 0)

object Quantif {
    const val PPQN = 96
    const val TICKS_MESURE = 4 * PPQN
    const val PAS = PPQN / 4 // double croche
    val GRILLES = listOf(0 to "Off", 48 to "1/8", 32 to "1/8T", 24 to "1/16", 16 to "1/16T", 12 to "1/32")

    /** Unité du swing : la croche si Timing Correct est en 1/8, sinon la double croche. */
    fun uniteSwing(grille: Int) = if (grille == 48) 48 else PAS

    /**
     * Position jouée d'une note stockée « droite » : le swing (50..75 %) retarde les contretemps
     * de l'unité, comme sur la MPC. Appliqué en direct à la lecture, il ne modifie pas la séquence.
     */
    fun swinguer(pos: Long, grille: Int, swing: Int): Long {
        val u = uniteSwing(grille).toLong()
        if (swing <= 50 || Math.floorMod(pos, 2 * u) != u) return pos
        return pos - u + 2 * u * swing / 100
    }

    /** Inverse de [swinguer] : position droite d'un contretemps swingué. */
    fun deswinguer(pos: Long, grille: Int, swing: Int): Long {
        val u = uniteSwing(grille).toLong()
        val d = 2 * u * swing / 100 - u
        return if (d > 0 && Math.floorMod(pos - d, 2 * u) == u) pos - d else pos
    }

    /** Point de grille (droit) le plus proche de [pos], comparé aux positions jouées avec le swing. */
    fun quantifier(pos: Long, grille: Int, swing: Int = 50): Long {
        if (grille <= 0) return pos
        val g = grille.toLong()
        val base = Math.floorDiv(pos, g)
        return (base - 1..base + 2).map { it * g }.minBy { abs(swinguer(it, grille, swing) - pos) }
    }
}

/** Séquence en boucle et ses réglages. Sans dépendance Android (testable). */
const val PADS_PAR_TRACK = 64

class Sequenceur {
    var nom = "" // vide : « Séquence N »
    var bpm = 120f
    var mesures = 2
    var grille = 24
    var swing = 50
    var metronome = 1 // 0 : non, 1 : pendant REC et le décompte, 2 : toujours
    var decompte = false
    val notes = mutableListOf<Note>()
    val longueur get() = mesures * Quantif.TICKS_MESURE
    /** Longueur propre de chaque track en mesures (0 : suit la séquence). */
    val longueursTracks = IntArray(8)
    /** Automation de la page Mod : clé = page * 16 + encodeur, points (tick, position 0..1) triés. */
    val automation = HashMap<Int, MutableList<Pair<Int, Float>>>()
    /** Rangées du séquenceur pas à pas (façon OXI), par pad : pad du kit ou pad de base d'un keygroup. */
    val lignes = HashMap<Int, Ligne>()

    fun longueurTrack(t: Int) = if (longueursTracks[t] > 0) longueursTracks[t] * Quantif.TICKS_MESURE else longueur

    private val ouvertes = HashMap<Long, Pair<Note, Long>>() // (pad, note) -> (note, début absolu)
    private fun cle(pad: Int, accord: Float) = pad.toLong() * 10000 + Math.round(accord * 10) + 5000

    /**
     * Frappe jouée en direct pendant l'enregistrement.
     * [tickBrut] et [tour] : position de la tête de lecture ; [decalage] : latence (en ticks) à retrancher.
     */
    fun ajouterFrappe(tickBrut: Int, tour: Long, pad: Int, velocite: Float, decalage: Int = 0, accord: Float = 0f, boucle: Int = longueur): Note {
        val l = boucle.toLong()
        val tete = tour * l + tickBrut
        val reel = tete - decalage
        val q = Quantif.quantifier(reel, grille, swing)
        val joue = Quantif.swinguer(q, grille, swing)
        // Si la note tombe plus loin que la tête de lecture, elle a déjà été entendue en direct :
        // on ne la rejoue pas à ce tour-là.
        val note = Note(Math.floorMod(q, l).toInt(), pad, velocite, 0, if (joue > tete) Math.floorDiv(joue, l) else -1, accord)
        notes.add(note)
        ouvertes[cle(pad, accord)] = note to reel
        return note
    }

    /** Frappe de Note Repeat : déjà jouée pile sur la grille par le moteur, ni latence ni quantification. */
    fun ajouterFrappeExacte(tick: Int, pad: Int, velocite: Float, accord: Float, longueur: Int): Note {
        val note = Note(Quantif.deswinguer(tick.toLong(), grille, swing).toInt(), pad, velocite, longueur, -1, accord)
        notes.add(note)
        return note
    }

    /** Relâchement du pad : fixe la durée de la note (utile en mode Note-on). */
    fun relacher(tickBrut: Int, tour: Long, pad: Int, decalage: Int = 0, boucle: Int = longueur, accord: Float = 0f) {
        val (note, debut) = ouvertes.remove(cle(pad, accord)) ?: return
        note.longueur = maxOf(1L, tour * boucle + tickBrut - decalage - debut).toInt()
    }

    fun tickDuPas(pas: Int): Int = pas * Quantif.PAS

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

    /** Double la longueur et recopie les coups de la première moitié dans la seconde. */
    fun doublerLongueur() {
        val l = longueur
        val copies = notes.filter { it.tick < l }.map { it.copy(tick = it.tick + l, sauterTour = -1) }
        notes.addAll(copies)
        mesures = minOf(mesures * 2, 32)
    }

    /** Divise la longueur par deux (les coups au-delà sont gardés mais ne jouent plus). */
    fun diviserLongueur() { mesures = maxOf(1, mesures / 2) }

    fun effacerTrack(track: Int) { notes.removeAll { it.pad / PADS_PAR_TRACK == track } }

    /** Ajoute une copie des coups de la track [src] sur la track [dst] (mêmes pads). */
    fun copierCoupsTrack(src: Int, dst: Int) {
        if (src == dst) return
        val copies = notes.filter { it.pad / PADS_PAR_TRACK == src }.map { it.copy(pad = it.pad + (dst - src) * PADS_PAR_TRACK, sauterTour = -1) }
        notes.addAll(copies)
    }

    fun effacerTout() { notes.clear(); automation.clear(); lignes.clear() }
}
