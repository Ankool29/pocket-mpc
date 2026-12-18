package com.ankool29.pocketmpc.modele

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ankool29.pocketmpc.audio.Moteur
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Cible d'un encodeur de la page Mod.
 * type 0 : réglage de pad (a = pad global, b = paramètre) ; 1 : track (a = track, b = 0 volume, 1 balance, 2 envoi rév., 3 envoi dél.) ;
 * 2 : insert (a = track, b = emplacement, c = paramètre) ; 3 : général (a = 0 taille rév., 1 amorti, 2 retour délai, 3 volume général) ;
 * 4 : synthé Plaits d'une track keygroup (a = track, b = réglage Synthe).
 * [min] et [max] : part de la plage balayée (0..1), max < min inverse le sens.
 */
data class Cible(val type: Int, val a: Int, val b: Int = 0, val c: Int = 0, val min: Float = 0f, val max: Float = 1f)

/** Un encodeur façon OXI E16 : jusqu'à 4 cibles, une couleur d'anneau, une action au clic. */
class Encodeur {
    var couleur by mutableIntStateOf(0)
    var clic by mutableIntStateOf(1) // 0 rien, 1 valeur par défaut, 2 bascule min/max, 3 réglage fin
    val cibles = mutableStateListOf<Cible>()
    var valeur by mutableStateOf(0f)
    var defaut by mutableStateOf(0f)
    var fin by mutableStateOf(false)
    // LFO : forme (0 = arrêt), synchro tempo ou vitesse libre, profondeur
    var lfoForme by mutableIntStateOf(0)
    var lfoSync by mutableStateOf(true)
    var lfoDiv by mutableIntStateOf(2)
    var lfoHz by mutableStateOf(1f)
    var lfoProf by mutableStateOf(0.5f)
    var aleatoire by mutableStateOf(true) // concerné par ALÉA
    var meneur by mutableIntStateOf(-1) // encodeur meneur du groupe (même page), -1 = aucun
    var actif by mutableIntStateOf(0) // cible jouée en mode « Échange »
    // Boucle du looper : points (temps, valeur), longueur, en ticks (synchro) ou en secondes
    var boucle by mutableStateOf<List<Pair<Float, Float>>>(emptyList())
    var boucleLong by mutableStateOf(0f)
    var boucleSync by mutableStateOf(true)
    var affiche by mutableStateOf(Float.NaN) // position modulée, pour l'anneau
    internal var boucleOrigine = 0.0
    internal var capture = false
    internal var captureDebut = 0f
    internal val pointsCapture = ArrayList<Pair<Float, Float>>()
    internal var fonduVers: Fondu? = null
    internal var ecrit = Float.NaN
    fun vide() = cibles.isEmpty()
}

data class Fondu(val de: Float, val vers: Float, val t0: Double, val duree: Float)

/** Réglages d'une page d'encodeurs : jeux de valeurs A et B pour le morph. */
class ModPage {
    var snapA by mutableStateOf<FloatArray?>(null)
    var snapB by mutableStateOf<FloatArray?>(null)
    var morph by mutableStateOf(0f)
}

object Mod {
    const val NB_PAGES = 12
    val COULEURS = listOf(0xFF3FD4CC, 0xFFE0243F, 0xFF2FBF71, 0xFFE6D84A, 0xFF2F8FE0, 0xFFE0A020, 0xFFB05CE0, 0xFFF2F2F4)
    val CLICS = listOf("Rien", "Défaut", "Bascule", "Fin", "Échange")
    val TYPES = listOf("Pad", "Track", "Insert", "Général", "Synth")
    /** Réglages du synthé pilotables : indice Synthe, nom, plage. */
    val PARAMS_SYNTH = listOf(
        Triple(Synthe.HARMO, "Harmoniques", 0f..1f), Triple(Synthe.TIMBRE, "Timbre", 0f..1f), Triple(Synthe.MORPH, "Morph", 0f..1f),
        Triple(Synthe.DECLIN, "Déclin LPG", 0f..1f), Triple(Synthe.COULEUR, "Couleur LPG", 0f..1f), Triple(Synthe.ATT, "Attaque", 0.001f..3f),
        Triple(Synthe.DEC, "Déclin", 0.01f..3f), Triple(Synthe.SUS, "Maintien", 0f..1f), Triple(Synthe.REL, "Relâchement", 0.005f..5f),
        Triple(Synthe.VOLUME, "Volume", 0f..1f), Triple(Synthe.AUX, "OUT/AUX", 0f..1f), Triple(Synthe.MOTEUR, "Moteur", 0f..23f), Triple(Synthe.GLISSE, "Slide", 0f..1f),
        Triple(Synthe.A_CUTOFF, "Coupure (analog.)", 0f..1f), Triple(Synthe.A_RESO, "Résonance (analog.)", 0f..1f), Triple(Synthe.A_ENVF, "Env filtre (analog.)", 0f..1f),
        Triple(Synthe.A_DRIVE, "Drive (analog.)", 0f..1f), Triple(Synthe.A_DESACC, "Désaccord (analog.)", 0f..1f), Triple(Synthe.A_MIX, "Osc 1/2 (analog.)", 0f..1f),
        Triple(Synthe.A_PW, "Largeur (analog.)", 0f..1f), Triple(Synthe.A_LFO_VIT, "LFO vitesse (analog.)", 0.05f..20f), Triple(Synthe.A_LFO_FILT, "LFO → filtre (analog.)", 0f..1f),
        Triple(Synthe.A_UNI, "Unisson (analog.)", 0f..1f), Triple(Synthe.A_CHORUS, "Chorus (analog.)", 0f..1f),
    )
    /** Réglages de pad pilotables : paramètre, nom, plage. */
    val PARAMS_PAD = listOf(
        Triple(Moteur.VOLUME, "Volume", 0f..1f), Triple(Moteur.PAN, "Pan", -1f..1f), Triple(Moteur.ACCORD, "Accord", -24f..24f),
        Triple(Moteur.FILTRE, "Filtre", 0f..1f), Triple(Moteur.RESO, "Résonance", 0f..1f), Triple(Moteur.ENV_REV, "Envoi rév.", 0f..1f),
        Triple(Moteur.ENV_DEL, "Envoi dél.", 0f..1f), Triple(Moteur.DEBUT, "Début", 0f..1f), Triple(Moteur.FIN, "Fin", 0f..1f),
        Triple(Moteur.ATT, "Attaque", 0f..2f), Triple(Moteur.DEC, "Déclin", 0f..2f), Triple(Moteur.SUS, "Maintien", 0f..1f),
        Triple(Moteur.REL, "Relâchement", 0.005f..3f),
    )
    val PARAMS_TRACK = listOf("Volume", "Balance", "Envoi rév.", "Envoi dél.")
    val PARAMS_GENERAL = listOf("Taille rév.", "Amorti rév.", "Retour délai", "Volume général")
    private val FX_GENERAL = listOf(Moteur.FX_REV_TAILLE, Moteur.FX_REV_AMORTI, Moteur.FX_DEL_RETOUR, Moteur.FX_VOLUME)

    fun plage(c: Cible): ClosedFloatingPointRange<Float> = when (c.type) {
        0 -> PARAMS_PAD.firstOrNull { it.first == c.b }?.third ?: 0f..1f
        1 -> when (c.b) { 0 -> 0f..1.25f; 1 -> -1f..1f; else -> 0f..1f }
        2 -> 0f..1f
        4 -> PARAMS_SYNTH.firstOrNull { it.first == c.b }?.third ?: 0f..1f
        else -> when (c.a) { 2 -> 0f..0.95f; 3 -> 0f..1f; else -> 0f..1f }
    }

    // Points d'automation : dernier tick écrit par encodeur, encodeurs tenus, dernières valeurs rejouées
    private val dernierTick = HashMap<Int, Int>()
    val tenus = HashSet<Int>()
    private val rejoues = HashMap<Int, Float>()

    fun cleAuto(page: Int, enc: Int) = page * 16 + enc

    // ---------- Learn : l'encodeur prend le prochain réglage bougé dans l'app ----------

    /** Encodeur en attente (page, encodeur), ou null. */
    var apprentissage by mutableStateOf<Pair<Int, Int>?>(null)
    /** Appelé après un learn réussi, avec le texte à afficher. */
    var surAppris: ((String) -> Unit)? = null

    /** À appeler quand l'utilisateur bouge un réglage : si un learn attend, ce réglage devient une cible. */
    fun apprendre(projet: Projet, c: Cible) {
        val (page, i) = apprentissage ?: return
        if (c.type == 0 && PARAMS_PAD.none { it.first == c.b }) return
        if (c.type == 4 && PARAMS_SYNTH.none { it.first == c.b }) return
        val e = projet.mod[page][i]
        apprentissage = null
        val existe = e.cibles.indexOfFirst { it.type == c.type && it.a == c.a && it.b == c.b && it.c == c.c }
        if (existe < 0) {
            if (e.cibles.size >= 4) e.cibles.removeAt(e.cibles.lastIndex)
            e.cibles.add(c)
        }
        if (e.cibles.size == 1) { e.valeur = position(projet, e); e.defaut = e.valeur }
        surAppris?.invoke("Encodeur ${i + 1} (page ${page + 1}) ← ${nom(projet, c)}")
    }

    /** Valeur réelle d'une cible (dans son unité). */
    fun lire(projet: Projet, c: Cible): Float = when (c.type) {
        0 -> Moteur.lire(c.a, c.b)
        1 -> projet.tracks[c.a].let { when (c.b) { 0 -> it.volume; 1 -> it.pan; 2 -> it.envRev; else -> it.envDel } }
        2 -> projet.tracks[c.a].inserts[c.b].p[c.c]
        4 -> projet.tracks[c.a].synth[c.b]
        else -> projet.fx[FX_GENERAL[c.a]]
    }

    fun ecrire(projet: Projet, c: Cible, x: Float) {
        when (c.type) {
            0 -> Moteur.regler(c.a, c.b, x)
            1 -> {
                val t = projet.tracks[c.a]
                when (c.b) { 0 -> t.volume = x; 1 -> t.pan = x; 2 -> t.envRev = x; else -> t.envDel = x }
                projet.appliquerMix()
            }
            2 -> { projet.tracks[c.a].inserts[c.b].p[c.c] = x; projet.appliquerInserts(c.a) }
            4 -> { projet.tracks[c.a].synth[c.b] = if (c.b == Synthe.MOTEUR) Math.round(x).toFloat() else x; projet.appliquerSynth(c.a) }
            else -> projet.reglerFx(FX_GENERAL[c.a], x)
        }
    }

    /** Valeur réelle de la cible pour une position d'encodeur [v] (0..1). */
    fun reel(c: Cible, v: Float): Float {
        val pl = plage(c)
        val n = c.min + v.coerceIn(0f, 1f) * (c.max - c.min)
        return pl.start + n * (pl.endInclusive - pl.start)
    }

    fun appliquer(projet: Projet, e: Encodeur, v: Float) {
        e.valeur = v.coerceIn(0f, 1f)
        e.fonduVers = null
        e.ecrit = e.valeur
        e.affiche = e.valeur
        for (c in ciblesActives(e)) ecrire(projet, c, reel(c, e.valeur))
    }

    /** Position affichée sur l'anneau : relue sur la première cible, pour suivre les réglages faits ailleurs. */
    fun position(projet: Projet, e: Encodeur): Float {
        val c = ciblesActives(e).firstOrNull() ?: return e.valeur
        val pl = plage(c)
        val n = (lire(projet, c) - pl.start) / (pl.endInclusive - pl.start)
        if (c.max == c.min) return e.valeur
        return ((n - c.min) / (c.max - c.min)).coerceIn(0f, 1f)
    }

    fun nom(projet: Projet, c: Cible): String = when (c.type) {
        0 -> "${Projet.nomPad(c.a)} ${PARAMS_PAD.firstOrNull { it.first == c.b }?.second ?: "?"}"
        1 -> "T${c.a + 1} ${PARAMS_TRACK[c.b]}"
        2 -> projet.tracks[c.a].inserts[c.b].let { ins -> "T${c.a + 1} ${Inserts.NOMS[ins.type].take(6)} ${Inserts.PARAMS[ins.type][c.c].ifBlank { "P${c.c + 1}" }}" }
        4 -> "T${c.a + 1} ${Synthe.nomParam(Math.round(projet.tracks[c.a].synth[Synthe.SOURCE]), c.b) ?: PARAMS_SYNTH.firstOrNull { it.first == c.b }?.second ?: "?"}"
        else -> PARAMS_GENERAL[c.a]
    }

    fun texte(projet: Projet, c: Cible, x: Float): String = when (c.type) {
        0 -> when (c.b) {
            Moteur.PAN -> if (x < -0.01f) "G ${(-x * 100).roundToInt()}" else if (x > 0.01f) "D ${(x * 100).roundToInt()}" else "Centre"
            Moteur.ACCORD -> "%+.1f dt".format(x)
            Moteur.ATT, Moteur.DEC, Moteur.REL -> "%.2f s".format(x)
            else -> "${(x * 100).roundToInt()} %"
        }
        1 -> when (c.b) {
            0 -> if (x <= 0.001f) "-∞ dB" else "%+.1f dB".format(20 * log10(x))
            1 -> if (x < -0.01f) "G ${(-x * 100).roundToInt()}" else if (x > 0.01f) "D ${(x * 100).roundToInt()}" else "Centre"
            else -> "${(x * 100).roundToInt()} %"
        }
        2 -> Inserts.texte(projet.tracks[c.a].inserts[c.b].type, c.c, x)
        4 -> when (c.b) {
            Synthe.MOTEUR -> Synthe.MOTEURS[Math.round(x).coerceIn(0, 23)].first
            Synthe.ATT, Synthe.DEC, Synthe.REL -> "%.2f s".format(x)
            else -> "${(x * 100).roundToInt()} %"
        }
        else -> "${(x * 100).roundToInt()} %"
    }

    // ---------- Automation ----------

    /** Enregistre la position [v] au [tick] de la séquence [seq] ; efface ce qui était entre le point précédent et celui-ci. */
    fun enregistrer(projet: Projet, seq: Int, cle: Int, tick: Int, v: Float, nouveau: Boolean) {
        val s = projet.sequences[seq]
        val l = s.longueur
        val t = Math.floorMod(tick, l)
        val piste = s.automation.getOrPut(cle) { mutableListOf() }
        val avant = if (nouveau) null else dernierTick[cle]
        when {
            avant == null || avant == t -> piste.removeAll { it.first == t }
            t > avant -> piste.removeAll { it.first > avant && it.first <= t } // garde le point précédent
            else -> piste.removeAll { it.first > avant || it.first <= t } // la boucle a repris au début
        }
        piste.add(t to v)
        piste.sortBy { it.first }
        dernierTick[cle] = t
        if (nouveau && piste.size == 1) projet.signalerAutomation()
    }

    /** Rejoue l'automation de la séquence qui joue (appelé par la boucle de l'interface). */
    fun rejouer(projet: Projet, seq: Int, tick: Long) {
        val s = projet.sequences[seq]
        for ((cle, piste) in s.automation) {
            if (piste.isEmpty() || cle in tenus) continue
            val e = projet.mod.getOrNull(cle / 16)?.getOrNull(cle % 16) ?: continue
            if (e.vide()) continue
            val t = Math.floorMod(tick, s.longueur.toLong()).toInt()
            // Interpolation linéaire entre le point précédent et le suivant (la piste boucle)
            val i = piste.indexOfLast { it.first <= t }
            val (t0, v0) = if (i >= 0) piste[i] else piste.last().let { (it.first - s.longueur) to it.second }
            val (t1, v1) = if (i + 1 < piste.size) piste[i + 1] else piste.first().let { (it.first + s.longueur) to it.second }
            val v = if (t1 == t0) v0 else v0 + (v1 - v0) * (t - t0).toFloat() / (t1 - t0)
            if (rejoues[cle]?.let { kotlin.math.abs(it - v) < 0.002f } == true) continue
            rejoues[cle] = v
            appliquer(projet, e, v)
        }
    }


    // ---------- Fonctions de l'E16 : LFO, looper, aléatoire, morph, presets, groupes, échange ----------

    val FORMES_LFO = listOf("Off", "Sinus", "Triangle", "Scie", "Carré", "Aléa")
    /** Divisions du LFO synchro : nom, durée d'un cycle en ticks. */
    val DIVS_LFO = listOf("4 mes." to 1536, "2 mes." to 768, "1 mes." to 384, "1/2" to 192, "1/4" to 96, "1/8" to 48, "1/16" to 24)
    /** Temps de fondu de l'aléatoire et des presets (secondes). */
    var fondu by mutableStateOf(0.5f)
    /** Horloge mise à jour à chaque image : secondes, ticks (lecture, ou au tempo quand la lecture est arrêtée). */
    var secondes = 0.0
        private set
    var ticks = 0.0
        private set
    private var derniereNanos = 0L

    /** Cibles pilotées : toutes, ou une seule quand le clic est « Échange ». */
    fun ciblesActives(e: Encodeur): List<Cible> =
        if (e.clic == 4 && e.cibles.size > 1) listOf(e.cibles[Math.floorMod(e.actif, e.cibles.size)]) else e.cibles

    fun anime(e: Encodeur) = !e.vide() && (e.lfoForme > 0 || e.boucle.size >= 2 || e.fonduVers != null)

    private fun ecrireSortie(projet: Projet, e: Encodeur, v: Float) {
        e.affiche = v
        if (kotlin.math.abs(v - e.ecrit) < 0.002f) return
        e.ecrit = v
        for (c in ciblesActives(e)) ecrire(projet, c, reel(c, v))
    }

    /** Tourner un encodeur à la main : les suiveurs du groupe bougent du même écart. */
    fun tourner(projet: Projet, page: Int, i: Int, v: Float) {
        val e = projet.mod[page][i]
        val ecart = v.coerceIn(0f, 1f) - e.valeur
        appliquer(projet, e, v)
        if (ecart != 0f) projet.mod[page].forEachIndexed { k, f -> if (k != i && f.meneur == i && !f.vide()) appliquer(projet, f, f.valeur + ecart) }
        if (e.capture) e.pointsCapture.add((if (e.boucleSync) ticks else secondes).toFloat() to e.valeur)
    }

    private fun onde(forme: Int, phase: Double, cycle: Long): Float {
        val p = (phase - kotlin.math.floor(phase)).toFloat()
        return when (forme) {
            1 -> 0.5f + 0.5f * kotlin.math.sin(2 * Math.PI * p).toFloat()
            2 -> if (p < 0.5f) 2 * p else 2 - 2 * p
            3 -> p
            4 -> if (p < 0.5f) 1f else 0f
            else -> ((cycle * 2654435761L xor 0x5bd1e995L) and 0xffff).toFloat() / 65535f // échantillonné-bloqué
        }
    }

    /** Appelé à chaque image : fondus, boucles, LFO. */
    fun animer(projet: Projet, nanos: Long, lecture: Boolean, posAbs: Long, bpm: Float) {
        val dt = if (derniereNanos == 0L) 0.0 else ((nanos - derniereNanos) / 1e9).coerceIn(0.0, 0.1)
        derniereNanos = nanos
        secondes += dt
        ticks = if (lecture) posAbs.toDouble() else ticks + dt * bpm * Quantif.PPQN / 60.0
        projet.mod.forEachIndexed { pg, page ->
            page.forEachIndexed { i, e ->
                if (!anime(e)) return@forEachIndexed
                val tenu = cleAuto(pg, i) in tenus
                e.fonduVers?.let { (de, vers, t0, duree) ->
                    val f = if (duree <= 0f) 1f else ((secondes - t0) / duree).toFloat()
                    e.valeur = if (f >= 1f) vers else de + (vers - de) * f
                    if (f >= 1f) e.fonduVers = null
                }
                if (e.boucle.size >= 2 && !tenu && !e.capture) {
                    val t = ((if (e.boucleSync) ticks else secondes) - e.boucleOrigine).toFloat()
                    val x = ((t % e.boucleLong) + e.boucleLong) % e.boucleLong
                    val pts = e.boucle
                    val k = pts.indexOfLast { it.first <= x }
                    val (x0, v0) = if (k >= 0) pts[k] else pts.last().let { (it.first - e.boucleLong) to it.second }
                    val (x1, v1) = if (k + 1 < pts.size) pts[k + 1] else pts.first().let { (it.first + e.boucleLong) to it.second }
                    e.valeur = if (x1 <= x0) v0 else v0 + (v1 - v0) * (x - x0) / (x1 - x0)
                }
                var sortie = e.valeur
                if (e.lfoForme > 0) {
                    val ph = if (e.lfoSync) ticks / DIVS_LFO[e.lfoDiv.coerceIn(0, DIVS_LFO.lastIndex)].second else secondes * e.lfoHz
                    sortie = (sortie + e.lfoProf * (onde(e.lfoForme, ph, kotlin.math.floor(ph).toLong()) - 0.5f)).coerceIn(0f, 1f)
                }
                ecrireSortie(projet, e, sortie)
            }
        }
    }

    // Looper par encodeur : on capture le geste du doigt posé au doigt levé, puis il tourne en boucle.
    fun debutCapture(e: Encodeur) {
        e.boucle = emptyList()
        e.pointsCapture.clear()
        e.capture = true
        e.captureDebut = (if (e.boucleSync) ticks else secondes).toFloat()
        e.pointsCapture.add(e.captureDebut to e.valeur)
    }

    fun finCapture(e: Encodeur) {
        if (!e.capture) return
        e.capture = false
        val fin = (if (e.boucleSync) ticks else secondes).toFloat()
        var longueur = fin - e.captureDebut
        if (e.boucleSync) longueur = maxOf(1, Math.round(longueur / Quantif.PPQN)) * Quantif.PPQN.toFloat() // arrondi au temps
        if (longueur <= 0.05f || e.pointsCapture.size < 2) { e.pointsCapture.clear(); return }
        e.boucleLong = longueur
        e.boucleOrigine = e.captureDebut.toDouble()
        e.boucle = e.pointsCapture.map { (it.first - e.captureDebut).coerceIn(0f, longueur * 0.999f) to it.second }.distinctBy { it.first }
        e.pointsCapture.clear()
    }

    /** Aléatoire sur les encodeurs choisis de la page, avec fondu. */
    fun aleatoire(projet: Projet, page: Int) {
        for (e in projet.mod[page]) if (!e.vide() && e.aleatoire) fondreVers(e, kotlin.random.Random.nextFloat())
    }

    private fun fondreVers(e: Encodeur, v: Float) {
        if (fondu <= 0.01f) { e.valeur = v; e.ecrit = Float.NaN; e.fonduVers = Fondu(v, v, secondes, 0f); return }
        e.fonduVers = Fondu(e.valeur, v, secondes, fondu)
    }

    /** Morph : mémoriser A ou B (valeurs de la page), puis glisser de l'un à l'autre. */
    fun memoriser(projet: Projet, page: Int, b: Boolean) {
        val snap = FloatArray(16) { k -> projet.mod[page][k].let { if (it.vide()) Float.NaN else it.valeur } }
        if (b) projet.modPages[page].snapB = snap else projet.modPages[page].snapA = snap
    }

    fun morpher(projet: Projet, page: Int, x: Float) {
        val mp = projet.modPages[page]
        mp.morph = x
        val a = mp.snapA ?: return
        val b = mp.snapB ?: return
        projet.mod[page].forEachIndexed { k, e -> if (!e.vide() && !a[k].isNaN() && !b[k].isNaN()) appliquer(projet, e, a[k] + (b[k] - a[k]) * x) }
    }

    /** Presets : les valeurs des 12 pages d'encodeurs. */
    fun sauverPreset(projet: Projet, n: Int) {
        projet.modPresets[n] = FloatArray(NB_PAGES * 16) { k -> projet.mod[k / 16][k % 16].let { if (it.vide()) Float.NaN else it.valeur } }
    }

    fun rappelerPreset(projet: Projet, n: Int) {
        val p = projet.modPresets[n] ?: return
        for (k in p.indices) if (!p[k].isNaN()) projet.mod[k / 16][k % 16].let { if (!it.vide()) fondreVers(it, p[k]) }
    }

    fun extraVersJson(projet: Projet): JSONObject {
        fun tab(f: FloatArray?) = f?.let { a -> JSONArray().also { j -> a.forEach { v -> j.put(if (v.isNaN()) -1.0 else v.toDouble()) } } }
        val pages = JSONArray()
        projet.modPages.forEach { mp -> pages.put(JSONObject().put("a", tab(mp.snapA) ?: JSONObject.NULL).put("b", tab(mp.snapB) ?: JSONObject.NULL).put("morph", mp.morph.toDouble())) }
        val presets = JSONArray()
        projet.modPresets.forEach { presets.put(tab(it) ?: JSONObject.NULL) }
        return JSONObject().put("pages", pages).put("presets", presets).put("fondu", fondu.toDouble())
    }

    fun extraDepuisJson(projet: Projet, o: JSONObject) {
        fun tab(j: JSONArray?) = j?.let { a -> FloatArray(a.length()) { k -> a.optDouble(k, -1.0).toFloat().let { if (it < 0f) Float.NaN else it } } }
        fondu = o.optDouble("fondu", 0.5).toFloat()
        o.optJSONArray("pages")?.let { a ->
            for (k in 0 until minOf(a.length(), NB_PAGES)) a.optJSONObject(k)?.let { p ->
                projet.modPages[k].snapA = tab(p.optJSONArray("a")); projet.modPages[k].snapB = tab(p.optJSONArray("b"))
                projet.modPages[k].morph = p.optDouble("morph", 0.0).toFloat()
            }
        }
        o.optJSONArray("presets")?.let { a -> for (k in 0 until minOf(a.length(), 16)) projet.modPresets[k] = tab(a.optJSONArray(k)) }
    }

    // ---------- Sauvegarde ----------

    fun versJson(mod: List<List<Encodeur>>): JSONArray {
        val a = JSONArray()
        mod.forEachIndexed { p, page ->
            page.forEachIndexed { i, e ->
                if (e.vide()) return@forEachIndexed
                a.put(
                    JSONObject().put("page", p).put("enc", i).put("couleur", e.couleur).put("clic", e.clic)
                        .put("valeur", e.valeur.toDouble()).put("defaut", e.defaut.toDouble())
                        .put("lfo", JSONArray().put(e.lfoForme).put(e.lfoSync).put(e.lfoDiv).put(e.lfoHz.toDouble()).put(e.lfoProf.toDouble()))
                        .put("alea", e.aleatoire).put("meneur", e.meneur).put("actif", e.actif).put("boucleSync", e.boucleSync)
                        .put("boucleLong", e.boucleLong.toDouble()).put("boucle", JSONArray().also { b -> e.boucle.forEach { (t, v) -> b.put(t.toDouble()).put(v.toDouble()) } }).put("cibles", JSONArray().also { ca ->
                            for (c in e.cibles) ca.put(JSONArray().put(c.type).put(c.a).put(c.b).put(c.c).put(c.min.toDouble()).put(c.max.toDouble()))
                        }),
                )
            }
        }
        return a
    }

    fun depuisJson(a: JSONArray, mod: List<List<Encodeur>>) {
        for (k in 0 until a.length()) {
            val o = a.getJSONObject(k)
            val e = mod.getOrNull(o.optInt("page"))?.getOrNull(o.optInt("enc")) ?: continue
            e.couleur = o.optInt("couleur", 0)
            e.clic = o.optInt("clic", 1)
            e.valeur = o.optDouble("valeur", 0.0).toFloat()
            e.defaut = o.optDouble("defaut", 0.0).toFloat()
            o.optJSONArray("lfo")?.let { l ->
                e.lfoForme = l.optInt(0); e.lfoSync = l.optBoolean(1, true); e.lfoDiv = l.optInt(2, 2)
                e.lfoHz = l.optDouble(3, 1.0).toFloat(); e.lfoProf = l.optDouble(4, 0.5).toFloat()
            }
            e.aleatoire = o.optBoolean("alea", true)
            e.meneur = o.optInt("meneur", -1)
            e.actif = o.optInt("actif", 0)
            e.boucleSync = o.optBoolean("boucleSync", true)
            e.boucleLong = o.optDouble("boucleLong", 0.0).toFloat()
            o.optJSONArray("boucle")?.let { b -> e.boucle = (0 until b.length() / 2).map { k -> b.getDouble(2 * k).toFloat() to b.getDouble(2 * k + 1).toFloat() } }
            val ca = o.optJSONArray("cibles") ?: continue
            for (j in 0 until ca.length()) {
                val c = ca.getJSONArray(j)
                e.cibles.add(Cible(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getDouble(4).toFloat(), c.getDouble(5).toFloat()))
            }
        }
    }
}
