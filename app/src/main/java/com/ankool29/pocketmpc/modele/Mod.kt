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
    fun vide() = cibles.isEmpty()
}

object Mod {
    const val NB_PAGES = 12
    val COULEURS = listOf(0xFF3FD4CC, 0xFFE0243F, 0xFF2FBF71, 0xFFE6D84A, 0xFF2F8FE0, 0xFFE0A020, 0xFFB05CE0, 0xFFF2F2F4)
    val CLICS = listOf("Rien", "Défaut", "Bascule", "Fin")
    val TYPES = listOf("Pad", "Track", "Insert", "Général", "Synth")
    /** Réglages du synthé pilotables : indice Synthe, nom, plage. */
    val PARAMS_SYNTH = listOf(
        Triple(Synthe.HARMO, "Harmoniques", 0f..1f), Triple(Synthe.TIMBRE, "Timbre", 0f..1f), Triple(Synthe.MORPH, "Morph", 0f..1f),
        Triple(Synthe.DECLIN, "Déclin LPG", 0f..1f), Triple(Synthe.COULEUR, "Couleur LPG", 0f..1f), Triple(Synthe.ATT, "Attaque", 0.001f..3f),
        Triple(Synthe.DEC, "Déclin", 0.01f..3f), Triple(Synthe.SUS, "Maintien", 0f..1f), Triple(Synthe.REL, "Relâchement", 0.005f..5f),
        Triple(Synthe.VOLUME, "Volume", 0f..1f), Triple(Synthe.AUX, "OUT/AUX", 0f..1f), Triple(Synthe.MOTEUR, "Moteur", 0f..23f), Triple(Synthe.GLISSE, "Slide", 0f..1f),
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
        for (c in e.cibles) ecrire(projet, c, reel(c, e.valeur))
    }

    /** Position affichée sur l'anneau : relue sur la première cible, pour suivre les réglages faits ailleurs. */
    fun position(projet: Projet, e: Encodeur): Float {
        val c = e.cibles.firstOrNull() ?: return e.valeur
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

    // ---------- Sauvegarde ----------

    fun versJson(mod: List<List<Encodeur>>): JSONArray {
        val a = JSONArray()
        mod.forEachIndexed { p, page ->
            page.forEachIndexed { i, e ->
                if (e.vide()) return@forEachIndexed
                a.put(
                    JSONObject().put("page", p).put("enc", i).put("couleur", e.couleur).put("clic", e.clic)
                        .put("valeur", e.valeur.toDouble()).put("defaut", e.defaut.toDouble()).put("cibles", JSONArray().also { ca ->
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
            val ca = o.optJSONArray("cibles") ?: continue
            for (j in 0 until ca.length()) {
                val c = ca.getJSONArray(j)
                e.cibles.add(Cible(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getDouble(4).toFloat(), c.getDouble(5).toFloat()))
            }
        }
    }
}
