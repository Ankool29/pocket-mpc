package com.ankool29.pocketmpc.modele

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ankool29.pocketmpc.audio.Decodeur
import com.ankool29.pocketmpc.audio.Moteur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.roundToInt

/** Une track : un kit de 64 pads (drum) ou un keygroup (futurs moteurs de synthèse). */
/** Un effet d'insert : type (voir Inserts.NOMS), actif, 6 paramètres normalisés. */
class InsertInfo {
    var type by mutableIntStateOf(0)
    var actif by mutableStateOf(true)
    val p = mutableStateListOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
    fun choisir(t: Int) {
        type = t
        Inserts.DEFAUTS[t].forEachIndexed { k, v -> p[k] = v }
        actif = true
    }
}

object Inserts {
    val NOMS = listOf(
        "Aucun", "Filtre", "EQ 3 bandes", "Compresseur", "Saturation", "Bitcrusher",
        "Chorus", "Flanger", "Phaser", "Délai tempo", "Délai bande", "Réverbe plaque", "Transitoires", "Stéréo", "Trémolo / Auto-pan", "Sidechain", "Nuages (granulaire)",
        // Dix effets Airwindows (même ordre que AwIns dans le moteur)
        "Réverbe galactique", "Réverbe chambre", "Réverbe matrice", "Réverbe infinie", "Bande studio", "Bande vintage", "Préampli console", "Densité", "Compresseur doux", "Écrêteur",
    )
    /** Noms des 6 paramètres ; un nom vide = paramètre non utilisé (caché). */
    val PARAMS = listOf(
        listOf("", "", "", "", "", ""),
        listOf("Fréquence", "Résonance", "Type", "Mélange", "", ""),
        listOf("Graves", "Médiums", "Aigus", "Sortie", "", ""),
        listOf("Seuil", "Ratio", "Relâche", "Gain", "", ""),
        listOf("Drive", "Tonalité", "Mélange", "Sortie", "", ""),
        listOf("Bits", "Réduction", "Mélange", "Sortie", "", ""),
        listOf("Vitesse", "Profondeur", "Largeur", "Mélange", "", ""),
        listOf("Vitesse", "Profondeur", "Retour", "Mélange", "", ""),
        listOf("Vitesse", "Profondeur", "Retour", "Mélange", "", ""),
        listOf("Temps", "Retour", "Tonalité", "Ping-pong", "Mélange", ""),
        listOf("Temps", "Retour", "Usure", "Saturation", "Tonalité", "Mélange"),
        listOf("Taille", "Amorti", "Pré-délai", "Shimmer", "Modulation", "Mélange"),
        listOf("Attaque", "Maintien", "Sortie", "", "", ""),
        listOf("Largeur", "Graves mono", "Sortie", "", "", ""),
        listOf("Vitesse", "Profondeur", "Forme", "Mode", "", ""),
        listOf("Source", "Seuil", "Profondeur", "Relâche", "", ""),
        listOf("Position", "Taille", "Hauteur", "Densité", "Texture", "Mélange"),
        listOf("Renouveler", "Brillance", "Désaccord", "Grandeur", "Mélange", ""),
        listOf("Grandeur", "Longueur", "Clarté", "Noirceur", "Mélange", ""),
        listOf("Filtre", "Amorti", "Taille", "Couleur", "Vibrato", "Mélange"),
        listOf("Filtre", "Amorti", "Taille", "Mélange", "", ""),
        listOf("Entrée", "Douceur", "Tête grave", "Flutter", "Sortie", "Mélange"),
        listOf("Entrée", "Aigus", "Graves", "Flutter", "Sortie", "Mélange"),
        listOf("Entrée", "Sortie", "", "", "", ""),
        listOf("Densité", "Coupe-bas", "Sortie", "Mélange", "", ""),
        listOf("Pression", "Vitesse", "Caractère", "Sortie", "", ""),
        listOf("Boost", "Douceur", "Graves", "Écoute", "", ""),
    )
    val DEFAUTS = listOf(
        listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
        listOf(0.6f, 0.3f, 0f, 1f, 0.5f, 0.5f),
        listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
        listOf(0.6f, 0.3f, 0.2f, 0.15f, 0.5f, 0.5f),
        listOf(0.3f, 0.8f, 1f, 0.6f, 0.5f, 0.5f),
        listOf(0.5f, 0.2f, 1f, 0.75f, 0.5f, 0.5f),
        listOf(0.35f, 0.5f, 0.7f, 0.5f, 0.5f, 0.5f),
        listOf(0.3f, 0.6f, 0.6f, 0.5f, 0.5f, 0.5f),
        listOf(0.3f, 0.6f, 0.5f, 0.6f, 0.5f, 0.5f),
        listOf(7 / 12f, 0.4f, 0.6f, 0f, 0.3f, 0.5f),
        listOf(0.55f, 0.45f, 0.4f, 0.3f, 0.5f, 0.35f),
        listOf(0.6f, 0.4f, 0.1f, 0f, 0.3f, 0.3f),
        listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
        listOf(0.6f, 0f, 0.5f, 0.5f, 0.5f, 0.5f),
        listOf(5 / 12f, 0.6f, 0.2f, 0f, 0.5f, 0.5f),
        listOf(0f, 0.6f, 0.7f, 0.25f, 0.5f, 0.5f),
        listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
        listOf(0.5f, 0.5f, 0.5f, 1f, 0.35f, 0.5f),
        listOf(0.35f, 0.35f, 0.5f, 0.5f, 0.35f, 0.5f),
        listOf(1f, 0.3f, 0.5f, 0.5f, 0.2f, 0.35f),
        listOf(1f, 0.3f, 0.5f, 0.3f, 0.5f, 0.5f),
        listOf(0.5f, 0.5f, 0.5f, 0.3f, 0.5f, 1f),
        listOf(0.5f, 0.562341f, 0.562341f, 0.3f, 0.5f, 1f),
        listOf(0.1f, 1f, 0.5f, 0.5f, 0.5f, 0.5f),
        listOf(0.4f, 0f, 1f, 1f, 0.5f, 0.5f),
        listOf(0.4f, 0.2f, 1f, 1f, 0.5f, 0.5f),
        listOf(0.3f, 0.5f, 0.5f, 0f, 0.5f, 0.5f),
    )
    private val DIVS = listOf("1/32", "1/16T", "1/16", "1/8T", "1/16.", "1/8", "1/4T", "1/8.", "1/4", "1/2T", "1/4.", "1/2", "1 mesure")
    private fun div(v: Float) = DIVS[(v * (DIVS.size - 1) + 0.5f).toInt().coerceIn(0, DIVS.lastIndex)]
    private fun pc(v: Float) = "${(v * 100).roundToInt()} %"
    private fun hz(x: Double) = if (x >= 1000) "%.1f kHz".format(x / 1000) else "${x.roundToInt()} Hz"

    /** Texte de la valeur, dans l'unité de l'effet. */
    fun texte(type: Int, k: Int, v: Float): String {
        fun db(x: Float) = "%+.1f dB".format(x)
        return when (type) {
            1 -> when (k) {
                0 -> (20 * Math.pow(1000.0, v.toDouble())).let { if (it >= 1000) "%.1f kHz".format(it / 1000) else "${it.toInt()} Hz" }
                2 -> if (v < 0.34f) "Passe-bas" else if (v < 0.67f) "Passe-bande" else "Passe-haut"
                else -> "${(v * 100).toInt()} %"
            }
            2 -> db((v - 0.5f) * 24f)
            3 -> when (k) {
                0 -> db(-40f + 40f * v)
                1 -> "%.1f:1".format(1f + 19f * v * v)
                2 -> "${(20 + 980 * v).toInt()} ms"
                else -> db(24f * v)
            }
            4 -> when (k) {
                0 -> db(36f * v)
                1 -> "%.1f kHz".format(Math.pow(20.0, v.toDouble()))
                2 -> "${(v * 100).toInt()} %"
                else -> db(-18f + 24f * v)
            }
            5 -> when (k) {
                0 -> "%.1f bits".format(16f - 14f * v)
                1 -> "÷${1 + (31f * v * v).toInt()}"
                2 -> "${(v * 100).toInt()} %"
                else -> db(-18f + 24f * v)
            }
            6, 7, 8 -> when (k) {
                0 -> "%.2f Hz".format((if (type == 8) 0.03 * Math.pow(150.0, v.toDouble()) else 0.05 * Math.pow(100.0, v.toDouble())))
                else -> pc(v)
            }
            9 -> when (k) { 0 -> div(v); 2 -> hz(500 * Math.pow(36.0, v.toDouble())); else -> pc(v) }
            10 -> when (k) { 0 -> "${(30 * Math.pow(40.0, v.toDouble())).roundToInt()} ms"; 4 -> hz(500 * Math.pow(36.0, v.toDouble())); else -> pc(v) }
            11 -> when (k) { 2 -> "${(200 * v).roundToInt()} ms"; else -> pc(v) }
            12 -> when (k) { 2 -> db(-12f + 24f * v); else -> "%+d".format(((v - 0.5f) * 200).roundToInt()) }
            13 -> when (k) { 0 -> "${(v * 200).roundToInt()} %"; 1 -> if (v <= 0.02f) "Arrêt" else hz(40 * Math.pow(10.0, v.toDouble())); else -> db(-12f + 24f * v) }
            14 -> when (k) { 0 -> div(v); 2 -> if (v < 0.15f) "Sinus" else if (v > 0.85f) "Carré" else pc(v); 3 -> if (v < 0.5f) "Trémolo" else "Auto-pan"; else -> pc(v) }
            15 -> when (k) { 0 -> "Track ${(v * 7 + 0.5f).toInt() + 1}"; 1 -> db(-50f + 50f * v); 3 -> "${(30 + 770 * v).roundToInt()} ms"; else -> pc(v) }
            16 -> when (k) { 2 -> "%+.1f dt".format((v - 0.5f) * 48f); else -> pc(v) }
            21 -> if (k == 0 || k == 4) db((v - 0.5f) * 24f) else pc(v)
            22 -> when (k) { 0, 4 -> db(36f * v - 18f); 1, 2 -> "%.0f ips".format(148.5f * v * v * v * v + 1.5f); else -> pc(v) }
            24 -> if (k == 0) "%+.1f".format(5f * v - 1f) else pc(v)
            25 -> if (k == 2) "%+d".format(((v - 0.5f) * 200).roundToInt()) else pc(v)
            26 -> when (k) { 0 -> db(18f * v); 3 -> listOf("Normal", "Atténué", "Écrêtage seul")[(v * 2.999f).toInt().coerceIn(0, 2)]; else -> pc(v) }
            17, 18, 19, 20, 23 -> pc(v)
            else -> ""
        }
    }
}

class TrackInfo(n: Int) {
    var nom by mutableStateOf("Track $n")
    var type by mutableIntStateOf(0) // 0 : drum kit, 1 : keygroup
    var volume by mutableStateOf(1f)
    var mute by mutableStateOf(false)
    var solo by mutableStateOf(false)
    var arme by mutableStateOf(true) // armée pour l'enregistrement
    var velocite by mutableStateOf(1f) // 1 = 100 %
    var pan by mutableStateOf(0f) // balance -1..1
    var envRev by mutableStateOf(0f)
    var envDel by mutableStateOf(0f)
    val inserts = List(4) { InsertInfo() }
    val synth = mutableStateListOf(*Synthe.DEFAUTS.toTypedArray()) // synthé Plaits (keygroup)
    var gamme by mutableIntStateOf(0)
    var tonique by mutableIntStateOf(0)
    // Jeu aux pads (keygroup) : accords et arpégiateur
    var accords by mutableStateOf(false)
    var typeAccord by mutableIntStateOf(0)
    var renversement by mutableIntStateOf(0)
    var arp by mutableStateOf(false)
    var arpMode by mutableIntStateOf(0)
    var arpGrille by mutableIntStateOf(24)
    var arpOctaves by mutableIntStateOf(1)
    var arpDuree by mutableStateOf(0.5f)
    var arpLatch by mutableStateOf(false)
    var active by mutableStateOf(n == 1) // affichée dans le projet (New Track)
}

class PadInfo {
    var nom by mutableStateOf("")
    var source by mutableStateOf<String?>(null) // "kit:3" ou "fichier:<nom>.f32:<fréquence>"
    val couches = mutableStateListOf<String?>(null, null, null) // couches 2 à 4 : source
    val nomsCouches = mutableStateListOf("", "", "")
}

/** Le projet en cours : 64 pads, 8 séquences, le Song et les effets, enregistré dans le stockage de l'app. */
class Projet(private val ctx: Context) {
    val pads = List(NB_PADS) { PadInfo() }
    var version by mutableIntStateOf(0)
        private set
    @Volatile var pret = false
        private set

    /** Nom du projet ouvert (son dossier dans la bibliothèque). */
    val nom: String = Projets.courant(ctx)
    private val dossierSons = File(Projets.dossier(ctx, nom), "sons").apply { mkdirs() }
    private val fichier = File(Projets.dossier(ctx, nom), "projet.json")

    companion object {
        const val NB_TRACKS = 8
        const val PADS_PAR_TRACK = 64
        const val NB_PADS = NB_TRACKS * PADS_PAR_TRACK
        const val NB_SEQ = 8
        const val NB_BOUCLES = 4
        val NOMS_KIT = listOf(
            "Grosse caisse", "Caisse claire", "Charley fermé", "Charley ouvert",
            "Clap", "Tom grave", "Tom médium", "Tom aigu",
            "Rimshot", "Cloche", "Cymbale", "Shaker",
            "Basse 808", "Bip", "Accord", "Zap",
        )
        private val PARAMS = listOf(
            "debut" to Moteur.DEBUT, "fin" to Moteur.FIN, "volume" to Moteur.VOLUME,
            "pan" to Moteur.PAN, "accord" to Moteur.ACCORD, "mode" to Moteur.MODE,
            "filtre" to Moteur.FILTRE, "reso" to Moteur.RESO, "envRev" to Moteur.ENV_REV, "envDel" to Moteur.ENV_DEL,
            "inverse" to Moteur.INVERSE, "groupe" to Moteur.GROUPE, "poly" to Moteur.POLY, "att" to Moteur.ATT,
            "dec" to Moteur.DEC, "sus" to Moteur.SUS, "rel" to Moteur.REL, "finAccord" to Moteur.FIN_ACCORD,
            "mute" to Moteur.MUTE, "solo" to Moteur.SOLO,
            "boucle" to Moteur.BOUCLE, "debutBoucle" to Moteur.DEBUT_BOUCLE, "modeCouches" to Moteur.MODE_COUCHES,
            "sim1" to Moteur.SIM1, "sim2" to Moteur.SIM1 + 1, "sim3" to Moteur.SIM1 + 2, "sim4" to Moteur.SIM1 + 3,
            "vmin0" to Moteur.VMIN0, "vmax0" to Moteur.VMAX0,
        ) + (1..3).flatMap { c -> listOf("vol", "acc", "vmin", "vmax").mapIndexed { k, n -> "c$c$n" to Moteur.paramCouche(c, k) } }
        val FX_DEFAUT = listOf(0.6f, 0.5f, 72f, 0.35f, 0.8f)
        private val FX_CLES = listOf("taille", "amorti", "delai", "retour", "volume")
        fun nomPad(pad: Int) = "${"ABCD"[pad % PADS_PAR_TRACK / 16]}${pad % 16 + 1}"
        private fun defaut(param: Int) = when (param) {
            Moteur.FIN, Moteur.VOLUME, Moteur.FILTRE, Moteur.SUS, Moteur.VMAX0 -> 1.0
            in Moteur.COUCHE_BASE until Moteur.NB_PARAMS -> if ((param - Moteur.COUCHE_BASE) % 4 == 0 || (param - Moteur.COUCHE_BASE) % 4 == 3) 1.0 else 0.0
            Moteur.REL -> 0.02
            else -> 0.0
        }
    }

    // ---------- Mod (encodeurs façon OXI E16) ----------

    val mod = List(Mod.NB_PAGES) { List(16) { Encodeur() } }
    val modPages = List(Mod.NB_PAGES) { ModPage() }
    val modPresets = mutableStateListOf<FloatArray?>().apply { repeat(16) { add(null) } }

    /** Une piste d'automation vient d'apparaître ou de disparaître : rafraîchit l'affichage. */
    fun signalerAutomation() { versionSeq++ }

    // ---------- Séquences ----------

    /** Boucles du looper : fichier du son (nul : vide) et volume. Le reste vit dans le moteur. */
    class BoucleInfo { @Volatile var fichier: String? = null; var volume by mutableStateOf(1f); internal var version = -1 }
    val boucles = List(NB_BOUCLES) { BoucleInfo() }
    @Volatile private var suiviBoucles = false

    /** Enregistre dans le projet les boucles qui viennent de changer. */
    suspend fun suivreBoucles() {
        if (!pret || gele || suiviBoucles) return
        suiviBoucles = true
        try {
            val e = Moteur.looperEtats()
            for ((i, b) in boucles.withIndex()) {
                val etat = e[8 * i].toInt()
                val version = e[8 * i + 4].toInt()
                if (etat == Moteur.BOUCLE_VIDE) { b.fichier = null; b.version = version; continue }
                if (etat == Moteur.BOUCLE_ARMEE || etat == Moteur.BOUCLE_PRISE || e[8 * i + 6] > 0.5f || version == b.version) continue
                withContext(Dispatchers.IO) {
                    val d = Moteur.looperLire(i)
                    if (d.isNotEmpty() && !gele) {
                        val f = File(dossierSons, UUID.randomUUID().toString() + ".f32")
                        runCatching { ecrireF32(f, d) }.onSuccess { b.fichier = f.name; b.version = version }
                    }
                }
            }
        } finally { suiviBoucles = false }
    }

    /** Copie une boucle dans le premier pad vide de la track active. Renvoie le pad, ou -1 s'il n'y en a pas. */
    fun padLibre(): Int = if (tracks[trackActive].type != 0) -1 else (0 until PADS_PAR_TRACK).map { trackActive * PADS_PAR_TRACK + it }.firstOrNull { pads[it].source == null } ?: -1

    val sequences = List(NB_SEQ) { Sequenceur() }
    var seqCourante by mutableIntStateOf(0)
        private set
    val sequence get() = sequences[seqCourante]
    var versionSeq by mutableIntStateOf(0)
        private set
    /** Historique d'annulation (30 niveaux) : séquence et ses notes avant chaque opération. */
    private val historique = ArrayDeque<Pair<Int, List<Note>>>()
    var nbAnnulations by mutableIntStateOf(0)
        private set
    val peutAnnuler get() = nbAnnulations > 0

    /** Envoie une séquence et ses réglages au moteur audio. */
    fun publier(i: Int = seqCourante) {
        val s = sequences[i]
        // Les notes d'une rangée (séquenceur pas à pas) peuvent dépasser la séquence : elles bouclent sur leur rangée
        val ns = s.notes.filter { it.pad in s.lignes || it.tick < s.longueurTrack((it.pad / PADS_PAR_TRACK).coerceIn(0, NB_TRACKS - 1)) }
        val lignes = s.lignes.entries.toList()
        Moteur.publierSequence(
            i,
            IntArray(ns.size) { Quantif.swinguer(ns[it].tick.toLong(), s.grille, s.swing).toInt() },
            IntArray(ns.size) { ns[it].pad }, FloatArray(ns.size) { ns[it].velocite },
            IntArray(ns.size) { ns[it].longueur }, LongArray(ns.size) { ns[it].sauterTour },
            FloatArray(ns.size) { ns[it].accord }, s.longueur, s.bpm, Quantif.uniteSwing(s.grille), s.swing,
            IntArray(NB_TRACKS) { s.longueursTracks[it] * Quantif.TICKS_MESURE },
            FloatArray(ns.size) { ns[it].proba }, IntArray(ns.size) { ns[it].ratchet },
            IntArray(lignes.size * 4) { k -> lignes[k / 4].let { (pad, l) -> when (k % 4) { 0 -> pad; 1 -> l.pas; 2 -> l.n; else -> l.sens } } },
        )
        if (i == seqCourante) Moteur.definirMetronome(s.metronome)
        versionSeq++
    }

    private fun publierTout() {
        for (i in 0 until NB_SEQ) publier(i)
        Moteur.choisirSequence(seqCourante)
        publierSong()
        for (k in fx.indices) Moteur.reglerFx(k, fx[k])
        appliquerMix()
    }

    /** Remplace le contenu de la séquence [dst] par celui de [src] (le nom de [dst] est gardé). */
    fun copierSequence(src: Int, dst: Int) {
        if (src == dst) return
        val a = sequences[src]
        sequences[dst].apply {
            bpm = a.bpm; mesures = a.mesures; grille = a.grille; swing = a.swing
            metronome = a.metronome; decompte = a.decompte
            automation.clear()
            a.automation.forEach { (k, v) -> automation[k] = v.toMutableList() }
            lignes.clear(); lignes.putAll(a.lignes)
            notes.clear()
            notes.addAll(a.notes.map { it.copy(sauterTour = -1) })
        }
        publier(dst)
    }

    /** Copie les 64 pads (sons et réglages) de la track [src] sur la track [dst]. */
    fun copierKit(src: Int, dst: Int) {
        if (src == dst) return
        for (i in 0 until PADS_PAR_TRACK) {
            val a = src * PADS_PAR_TRACK + i
            val b = dst * PADS_PAR_TRACK + i
            if (pads[a].source == null) {
                Moteur.vider(b)
                pads[b].nom = ""
                pads[b].source = null
            } else {
                Moteur.copier(a, b, Moteur.lire(a, Moteur.DEBUT), Moteur.lire(a, Moteur.FIN))
                pads[b].nom = pads[a].nom
                pads[b].source = pads[a].source
                for (c in 0 until 3) { pads[b].couches[c] = pads[a].couches[c]; pads[b].nomsCouches[c] = pads[a].nomsCouches[c] }
            }
        }
        tracks[dst].type = tracks[src].type
        tracks[dst].active = true
        version++
    }

    fun nomSequence(i: Int) = sequences[i].nom.ifBlank { "Séquence ${i + 1}" }

    fun renommerSequence(i: Int, nom: String) {
        sequences[i].nom = nom.trim()
        versionSeq++
    }

    /** Change de séquence ; pendant la lecture, le changement se fait en fin de boucle. */
    fun changerSequence(i: Int) {
        seqCourante = i
        Moteur.choisirSequence(i)
        publier(i)
    }

    /** Copie la séquence courante dans la première séquence vide et la sélectionne. */
    fun dupliquerSequence(): Int? {
        val cible = (0 until NB_SEQ).firstOrNull { it != seqCourante && sequences[it].notes.isEmpty() } ?: return null
        val src = sequence
        sequences[cible].apply {
            bpm = src.bpm; mesures = src.mesures; grille = src.grille; swing = src.swing
            metronome = src.metronome; decompte = src.decompte
            automation.clear()
            src.automation.forEach { (k, v) -> automation[k] = v.toMutableList() }
            lignes.clear(); lignes.putAll(src.lignes)
            notes.clear()
            notes.addAll(src.notes.map { it.copy(sauterTour = -1) })
        }
        changerSequence(cible)
        return cible
    }

    fun modifierSequence(memoriser: Boolean = false, action: Sequenceur.() -> Unit) {
        if (memoriser) memoriserPourAnnuler()
        sequence.action()
        publier()
    }

    fun memoriserPourAnnuler() {
        historique.addLast(seqCourante to sequence.notes.map { it.copy() })
        if (historique.size > 30) historique.removeFirst()
        nbAnnulations = historique.size
    }

    fun annuler() {
        val (i, a) = historique.removeLastOrNull() ?: return
        sequences[i].notes.clear()
        sequences[i].notes.addAll(a)
        nbAnnulations = historique.size
        publier(i)
    }

    fun basculerPas(pad: Int, pas: Int): Boolean = sequence.basculerPas(pad, pas).also { publier() }

    /** Intègre les frappes enregistrées par le moteur (voir Moteur.lireEnregistrements). */
    fun integrerEnregistrements(f: LongArray, decalage: Int, grilleRepeat: Int) {
        val touchees = HashSet<Int>()
        for (i in 0 until f.size / 7 * 7 step 7) {
            if (!tracks[(f[i + 1].toInt() / PADS_PAR_TRACK).coerceIn(0, NB_TRACKS - 1)].arme) continue // track non armée
            val idx = f[i + 6].toInt().coerceIn(0, NB_SEQ - 1)
            val s = sequences[idx]
            val tick = f[i].toInt()
            val pad = f[i + 1].toInt()
            val vel = f[i + 2] / 1000f
            val tour = f[i + 3]
            val accord = f[i + 4] / 100f
            val boucle = s.longueurTrack((pad / PADS_PAR_TRACK).coerceIn(0, NB_TRACKS - 1))
            when {
                f[i + 2] < 0 -> s.relacher(tick, tour, pad, decalage, boucle, accord)
                f[i + 5] == 1L -> s.ajouterFrappeExacte(tick, pad, vel, accord, maxOf(1, grilleRepeat / 2))
                else -> s.ajouterFrappe(tick, tour, pad, vel, decalage, accord, boucle)
            }
            touchees.add(idx)
        }
        touchees.forEach { publier(it) }
    }

    // ---------- Tracks ----------

    val tracks = List(NB_TRACKS) { TrackInfo(it + 1) }
    var trackActive by mutableIntStateOf(0)

    /** Envoie volume, mute et solo de chaque track au moteur. */
    fun appliquerMix() {
        val solo = tracks.any { it.solo }
        tracks.forEachIndexed { t, tr ->
            Moteur.reglerTrack(t, if (tr.mute || (solo && !tr.solo)) 0f else tr.volume)
            Moteur.reglerVelociteTrack(t, tr.velocite)
            Moteur.reglerTrackMix(t, tr.pan, tr.envRev, tr.envDel)
            appliquerInserts(t)
            appliquerSynth(t)
            appliquerSoloPads(t)
        }
    }

    /** Pad Mixer : prévient le moteur si un pad de la track [t] est en solo. */
    fun appliquerSynth(t: Int) {
        val tr = tracks[t]
        for (k in 0 until Synthe.NB) Moteur.reglerSynth(t, k, if (k == Synthe.SOURCE && tr.type != 1) 0f else tr.synth[k])
    }

    fun appliquerInserts(t: Int) {
        tracks[t].inserts.forEachIndexed { k, ins ->
            Moteur.reglerInsert(t, k, if (ins.actif) ins.type else 0, ins.p.toFloatArray())
        }
    }

    fun appliquerSoloPads(t: Int) {
        Moteur.reglerSoloPads(t, (0 until PADS_PAR_TRACK).any { Moteur.lire(t * PADS_PAR_TRACK + it, Moteur.SOLO) >= 0.5f })
    }

    val tracksActives get() = (0 until NB_TRACKS).filter { tracks[it].active }

    /** Track active suivante ou précédente ([sens] = 1 ou -1). */
    fun changerTrack(sens: Int) {
        val a = tracksActives
        val i = a.indexOf(trackActive)
        trackActive = a[Math.floorMod(i + sens, a.size)]
    }

    /** Active une nouvelle track vide (0 : drum kit, 1 : keygroup). Renvoie son numéro, ou null si les 8 sont prises. */
    fun nouvelleTrack(type: Int): Int? {
        val t = (0 until NB_TRACKS).firstOrNull { !tracks[it].active } ?: return null
        val n = tracks.count { it.active && it.type == type } + 1
        tracks[t].apply {
            active = true
            this.type = type
            nom = if (type == 0) "Drum $n" else "Keys $n"
            volume = 1f; velocite = 1f; mute = false; solo = false; arme = true
            Synthe.DEFAUTS.forEachIndexed { k, v -> synth[k] = v } // un nouveau keygroup joue Plaits
        }
        trackActive = t
        appliquerMix()
        return t
    }

    /** Retire une track : ses sons et ses coups (dans toutes les séquences) sont effacés. */
    fun supprimerTrack(t: Int) {
        if (tracksActives.size <= 1) return
        for (i in 0 until PADS_PAR_TRACK) vider(t * PADS_PAR_TRACK + i)
        sequences.forEachIndexed { i, s -> s.effacerTrack(t); s.longueursTracks[t] = 0; publier(i) }
        tracks[t].active = false
        tracks[t].mute = false
        tracks[t].solo = false
        trackActive = tracksActives.first()
        appliquerMix()
    }

    // ---------- Song ----------

    val song = mutableStateListOf<Pair<Int, Int>>() // (séquence, répétitions)
    var modeSong by mutableStateOf(false)
        private set

    private fun publierSong() {
        Moteur.publierSong(IntArray(song.size) { song[it].first }, IntArray(song.size) { song[it].second })
        Moteur.definirModeSong(modeSong)
        if (boucleSong >= song.size) boucleSong = -1
        Moteur.definirBoucleSong(boucleSong)
        Moteur.definirChangement(changement)
    }

    /** Next Sequence : 0 fin de boucle, 1 mesure suivante, 2 tout de suite. */
    var changement by mutableIntStateOf(0)
        private set
    fun reglerChangement(m: Int) { changement = m; Moteur.definirChangement(m) }

    /** Étape où le Song repart après la dernière (-1 : il s'arrête). */
    var boucleSong by mutableIntStateOf(-1)
        private set
    fun reglerBoucleSong(e: Int) { boucleSong = e; Moteur.definirBoucleSong(e) }

    fun changerSeqEtape(i: Int, delta: Int) {
        val (s, r) = song[i]
        song[i] = ((s + delta + NB_SEQ) % NB_SEQ) to r
        publierSong()
    }
    fun deplacerEtape(i: Int, delta: Int) {
        val j = i + delta
        if (j !in song.indices) return
        val e = song.removeAt(i)
        song.add(j, e)
        if (boucleSong == i) boucleSong = j else if (boucleSong == j) boucleSong = i
        publierSong()
    }

    fun basculerModeSong() {
        modeSong = !modeSong
        Moteur.definirModeSong(modeSong)
    }

    fun ajouterEtape(seq: Int) { song.add(seq to 1); publierSong() }
    fun retirerEtape(i: Int) {
        song.removeAt(i)
        if (boucleSong == i) boucleSong = -1 else if (boucleSong > i) boucleSong--
        publierSong()
    }
    fun changerRepetitions(i: Int, delta: Int) {
        val (s, r) = song[i]
        song[i] = s to (r + delta).coerceIn(1, 99)
        publierSong()
    }

    // ---------- Effets ----------

    val fx = mutableStateListOf(*FX_DEFAUT.toTypedArray())

    fun reglerFx(i: Int, v: Float) {
        fx[i] = v
        Moteur.reglerFx(i, v)
    }

    // ---------- Ouverture et sons ----------

    suspend fun ouvrir() = withContext(Dispatchers.IO) {
        // Le moteur garde les sons du projet précédent : on repart de zéro
        Moteur.toutVider()
        chargerSansPerte()
        if (!tracks[trackActive].active) trackActive = tracksActives.firstOrNull() ?: 0.also { tracks[0].active = true }
        pret = true
        version++
        publierTout()
    }

    private fun kitUsine() {
        for (i in 0 until 16) {
            Moteur.chargerSonKit(i, i)
            reinitialiser(i)
            pads[i].nom = NOMS_KIT[i]
            pads[i].source = "kit:$i"
        }
    }

    private fun reinitialiser(pad: Int) {
        for ((_, p) in PARAMS) Moteur.regler(pad, p, defaut(p).toFloat())
    }

    /** Place un son enregistré (stéréo entrelacé) dans le pad. */
    suspend fun chargerEchantillon(pad: Int, donnees: FloatArray, freq: Int, nom: String) = withContext(Dispatchers.IO) {
        val f = File(dossierSons, UUID.randomUUID().toString() + ".f32")
        ecrireF32(f, donnees)
        Moteur.charger(pad, donnees, freq.toFloat())
        reinitialiser(pad)
        for (c in 0 until 3) if (pads[pad].couches[c] != null) { Moteur.viderCouche(pad, c); pads[pad].couches[c] = null; pads[pad].nomsCouches[c] = "" }
        pads[pad].nom = nom
        pads[pad].source = "fichier:${f.name}:$freq"
        version++
    }

    /** Prochain nom libre « Sample n ». */
    fun nomSample(): String {
        val pris = pads.mapNotNull { Regex("^Sample (\\d+)$").find(it.nom)?.groupValues?.get(1)?.toIntOrNull() }.toSet()
        return "Sample ${(1..999).first { it !in pris }}"
    }

    suspend fun chargerFichier(pad: Int, uri: Uri) = withContext(Dispatchers.IO) {
        val (donnees, freq) = Decodeur.decoder(ctx, uri)
        val f = File(dossierSons, UUID.randomUUID().toString() + ".f32")
        ecrireF32(f, donnees)
        Moteur.charger(pad, donnees, freq.toFloat())
        reinitialiser(pad)
        pads[pad].nom = nomFichier(uri)
        pads[pad].source = "fichier:${f.name}:$freq"
        version++
    }

    /** Charge un son dans la couche [c] (0..2) du pad. */
    suspend fun chargerCouche(pad: Int, c: Int, uri: Uri) = withContext(Dispatchers.IO) {
        val (donnees, freq) = Decodeur.decoder(ctx, uri)
        val f = File(dossierSons, UUID.randomUUID().toString() + ".f32")
        ecrireF32(f, donnees)
        Moteur.chargerCouche(pad, c, donnees, freq.toFloat())
        pads[pad].nomsCouches[c] = nomFichier(uri)
        pads[pad].couches[c] = "fichier:${f.name}:$freq"
        version++
    }

    fun viderCouche(pad: Int, c: Int) {
        Moteur.viderCouche(pad, c)
        pads[pad].couches[c] = null
        pads[pad].nomsCouches[c] = ""
        version++
    }

    fun vider(pad: Int) {
        for (c in 0 until 3) if (pads[pad].couches[c] != null) viderCouche(pad, c)
        Moteur.vider(pad)
        pads[pad].nom = ""
        pads[pad].source = null
        version++
    }

    /** Place chaque tranche du pad [src] sur les pads 1, 2, 3… de la [banque]. */
    fun decouperVers(src: Int, tranches: List<Pair<Float, Float>>, banque: Int) {
        val source = pads[src].source ?: return
        val base = pads[src].nom.ifBlank { "Tranche" }
        tranches.take(16).forEachIndexed { i, (a, b) ->
            val dst = src / PADS_PAR_TRACK * PADS_PAR_TRACK + banque * 16 + i
            Moteur.copier(src, dst, a, b)
            for (c in 0 until 3) { Moteur.viderCouche(dst, c); pads[dst].couches[c] = null; pads[dst].nomsCouches[c] = "" } // une tranche n'a pas de couches
            pads[dst].nom = "$base ${i + 1}"
            pads[dst].source = source
        }
        version++
    }

    // ---------- Export ----------

    /** Exporte la séquence courante ([tours] boucles) ou le Song en WAV. */
    suspend fun exporterWav(uri: Uri, song: Boolean, tours: Int): Boolean = withContext(Dispatchers.IO) {
        val pfd = ctx.contentResolver.openFileDescriptor(uri, "w") ?: return@withContext false
        Moteur.exporterWav(pfd.detachFd(), song, tours)
    }

    /** Exporte chaque pad de la [banque] en WAV (début, fin, accord, volume et filtre appliqués) dans le dossier choisi. */
    suspend fun exporterBanque(arbre: Uri, track: Int, banque: Int): Int = withContext(Dispatchers.IO) {
        val r = ctx.contentResolver
        val dossier = DocumentsContract.buildDocumentUriUsingTree(arbre, DocumentsContract.getTreeDocumentId(arbre))
        var n = 0
        for (i in 0 until 16) {
            val p = track * PADS_PAR_TRACK + banque * 16 + i
            if (pads[p].source == null) continue
            val nom = "${tracks[track].nom} ${"ABCD"[banque]}${(i + 1).toString().padStart(2, '0')} ${pads[p].nom}"
                .replace(Regex("[^\\p{L}\\p{N} _-]"), "_").trim()
            try {
                val doc = DocumentsContract.createDocument(r, dossier, "audio/wav", "$nom.wav") ?: continue
                val pfd = r.openFileDescriptor(doc, "w") ?: continue
                if (Moteur.exporterPad(pfd.detachFd(), p)) n++
            } catch (e: Exception) {
                // on passe au pad suivant
            }
        }
        n
    }

    // ---------- Sauvegarde ----------

    /** Vrai après un changement de projet : plus aucune écriture dans ce dossier. */
    @Volatile var gele = false

    /** Vrai si le projet a été lu sans erreur : sinon on ne supprime aucun son du dossier. */
    private var chargeOk = true
    private var dernierEcrit: String? = null
    private val secours get() = File(fichier.path + ".bak")

    /** Lecture du projet : en cas de fichier abîmé, on essaie la copie de secours, et on garde le fichier abîmé de côté. */
    private fun chargerSansPerte() {
        chargeOk = true
        for (f in listOf(fichier, secours)) {
            if (!f.exists()) continue
            try {
                restaurer(JSONObject(f.readText()))
                if (f != fichier) chargeOk = false // repris depuis la copie de secours
                return
            } catch (e: Exception) {
                chargeOk = false
            }
        }
        if (!chargeOk && fichier.exists()) runCatching { fichier.copyTo(File(fichier.parentFile, "projet-illisible-${System.currentTimeMillis()}.json"), true) }
        kitUsine()
    }

    /** Photo du projet (à prendre sur le fil d'interface) : le texte JSON et les sons utilisés. */
    private fun instantane(): Pair<String, Set<String>>? {
        if (!pret || gele) return null
        val tab = JSONArray()
        for (p in 0 until NB_PADS) {
            val o = JSONObject().put("nom", pads[p].nom).put("source", pads[p].source ?: JSONObject.NULL)
            if (pads[p].couches.any { it != null }) o.put("couches", JSONArray().also { a ->
                for (c in 0 until 3) a.put(JSONObject().put("source", pads[p].couches[c] ?: JSONObject.NULL).put("nom", pads[p].nomsCouches[c]))
            })
            for ((cle, param) in PARAMS) o.put(cle, Moteur.lire(p, param).toDouble())
            tab.put(o)
        }
        val seqs = JSONArray()
        for (s in sequences) seqs.put(versJson(s))
        val so = JSONArray()
        for ((s, r) in song) so.put(JSONArray().put(s).put(r))
        val effets = JSONObject()
        FX_CLES.forEachIndexed { k, cle -> effets.put(cle, fx[k].toDouble()) }
        val texte = JSONObject().put("version", 3).put("pads", tab).put("sequences", seqs)
                .put("seqCourante", seqCourante).put("trackActive", trackActive).put("tracks", JSONArray().also { a ->
                    for (t in tracks) a.put(JSONObject().put("nom", t.nom).put("type", t.type).put("volume", t.volume.toDouble()).put("mute", t.mute).put("solo", t.solo).put("arme", t.arme).put("velocite", t.velocite.toDouble()).put("active", t.active).put("pan", t.pan.toDouble()).put("envRev", t.envRev.toDouble()).put("envDel", t.envDel.toDouble()).put("synth", JSONObject().also { so -> Synthe.CLES.forEachIndexed { k, c -> so.put(c, t.synth[k].toDouble()) } }).put("gamme", t.gamme).put("tonique", t.tonique)
                    .put("jeu", JSONObject().put("accords", t.accords).put("type", t.typeAccord).put("renv", t.renversement).put("arp", t.arp).put("mode", t.arpMode).put("grille", t.arpGrille).put("oct", t.arpOctaves).put("duree", t.arpDuree.toDouble()).put("latch", t.arpLatch)).put("inserts", JSONArray().also { ia ->
                        for (ins in t.inserts) ia.put(JSONObject().put("type", ins.type).put("actif", ins.actif).put("p", JSONArray().also { pa -> ins.p.forEach { pa.put(it.toDouble()) } }))
                    }))
                }).put("song", so).put("songBoucle", boucleSong).put("changement", changement).put("fx", effets).put("mod", Mod.versJson(mod)).put("modExtra", Mod.extraVersJson(this)).put("looper", JSONArray().also { a ->
                    val e = Moteur.looperEtats()
                    boucles.forEachIndexed { i, b -> a.put(JSONObject().put("fichier", b.fichier ?: "").put("volume", b.volume.toDouble()).put("mesures", e[8 * i + 3].toInt()).put("bpm", e[8 * i + 7].toDouble()).put("joue", e[8 * i].toInt() != Moteur.BOUCLE_ARRET)) }
                }).toString()
        val utilises = pads.flatMap { listOf(it.source) + it.couches }.filterNotNull().filter { it.startsWith("fichier:") }.map { it.split(":")[1] }.toSet() + boucles.mapNotNull { it.fichier }
        return texte to utilises
    }

    /** Écriture sûre : fichier temporaire, puis renommage. L'ancienne version reste en copie de secours. */
    @Synchronized
    private fun ecrire(texte: String, utilises: Set<String>) {
        if (gele || texte == dernierEcrit) return
        val tmp = File(fichier.path + ".tmp")
        java.io.FileOutputStream(tmp).use { it.write(texte.toByteArray()); it.fd.sync() }
        if (fichier.exists()) fichier.renameTo(secours)
        if (!tmp.renameTo(fichier)) { tmp.copyTo(fichier, true); tmp.delete() }
        dernierEcrit = texte
        // Un son tout juste écrit n'est peut-être pas encore dans la photo du projet : on ne supprime que les plus vieux
        val limite = System.currentTimeMillis() - 120_000
        if (chargeOk) dossierSons.listFiles()?.forEach { if (it.name !in utilises && it.lastModified() < limite) it.delete() }
    }

    fun enregistrer() {
        val (t, u) = instantane() ?: return
        ecrire(t, u)
    }

    /** Sauvegarde automatique : la photo est prise ici, l'écriture se fait hors du fil d'interface. */
    suspend fun enregistrerEnFond() {
        val (t, u) = instantane() ?: return
        withContext(Dispatchers.IO) { runCatching { ecrire(t, u) } }
    }

    private fun versJson(s: Sequenceur): JSONObject {
        val notes = JSONArray()
        for (n in s.notes) notes.put(JSONArray().put(n.tick).put(n.pad).put(n.velocite.toDouble()).put(n.longueur).put(n.accord.toDouble()).also { if (n.proba < 1f || n.ratchet > 1) it.put(n.proba.toDouble()).put(n.ratchet) })
        return JSONObject().put("nom", s.nom).put("bpm", s.bpm.toDouble()).put("mesures", s.mesures).put("grille", s.grille)
            .put("swing", s.swing).put("longueursTracks", JSONArray(s.longueursTracks.toList())).put("clic", s.metronome).put("decompte", s.decompte).put("notes", notes)
            .put("lignes", JSONArray().also { la -> s.lignes.forEach { (pad, l) -> la.put(JSONArray().put(pad).put(l.pas).put(l.n).put(l.sens)) } })
            .put("auto", JSONObject().also { au -> for ((cle, pts) in s.automation) if (pts.isNotEmpty()) au.put("$cle", JSONArray().also { a -> pts.forEach { a.put(JSONArray().put(it.first).put(it.second.toDouble())) } }) })
    }

    private fun depuisJson(js: JSONObject, s: Sequenceur) {
        s.nom = js.optString("nom", "")
        s.bpm = js.optDouble("bpm", 120.0).toFloat()
        s.mesures = js.optInt("mesures", 2)
        s.grille = js.optInt("grille", 24)
        s.swing = js.optInt("swing", 50)
        js.optJSONArray("longueursTracks")?.let { a -> for (t in 0 until minOf(8, a.length())) s.longueursTracks[t] = a.getInt(t) }
        s.metronome = if (js.has("clic")) js.optInt("clic", 1) else if (js.optBoolean("metronome", true)) 1 else 0
        s.decompte = js.optBoolean("decompte", false)
        s.lignes.clear()
        js.optJSONArray("lignes")?.let { la -> for (k in 0 until la.length()) la.getJSONArray(k).let { s.lignes[it.getInt(0)] = Ligne(it.getInt(1), it.getInt(2), it.getInt(3)) } }
        js.optJSONObject("auto")?.let { au ->
            for (cle in au.keys()) {
                val a = au.getJSONArray(cle)
                s.automation[cle.toInt()] = MutableList(a.length()) { a.getJSONArray(it).let { p -> p.getInt(0) to p.getDouble(1).toFloat() } }
            }
        }
        val n = js.optJSONArray("notes") ?: return
        for (i in 0 until n.length()) {
            val a = n.getJSONArray(i)
            s.notes.add(Note(a.getInt(0), a.getInt(1), a.getDouble(2).toFloat(), a.getInt(3), -1, a.optDouble(4, 0.0).toFloat(), a.optDouble(5, 1.0).toFloat(), a.optInt(6, 1)))
        }
    }

    private fun restaurer(json: JSONObject) {
        val tab = json.getJSONArray("pads")
        val dejaCharges = HashMap<String, Int>()
        for (p in 0 until minOf(NB_PADS, tab.length())) {
            val o = tab.getJSONObject(p)
            val source = if (o.isNull("source")) null else o.getString("source")
            if (source == null) continue
            val premier = dejaCharges[source]
            if (premier != null) {
                Moteur.copier(premier, p, 0f, 1f) // même son partagé (tranches)
                for (c in 0 until 3) Moteur.viderCouche(p, c) // les couches de l'autre pad ne suivent pas
            } else {
                if (!chargerSource(p, source)) continue
                dejaCharges[source] = p
            }
            pads[p].nom = o.optString("nom")
            pads[p].source = source
            for ((cle, param) in PARAMS) Moteur.regler(p, param, o.optDouble(cle, defaut(param)).toFloat())
            o.optJSONArray("couches")?.let { a ->
                for (c in 0 until minOf(3, a.length())) {
                    val co = a.getJSONObject(c)
                    val src = if (co.isNull("source")) null else co.getString("source")
                    if (src != null && chargerSource(p, src, c)) {
                        pads[p].couches[c] = src
                        pads[p].nomsCouches[c] = co.optString("nom")
                    }
                }
            }
        }
        val seqs = json.optJSONArray("sequences")
        if (seqs != null) {
            for (i in 0 until minOf(NB_SEQ, seqs.length())) depuisJson(seqs.getJSONObject(i), sequences[i])
        } else {
            json.optJSONObject("sequence")?.let { depuisJson(it, sequences[0]) } // ancien format
        }
        // Anciens projets : une track est active si elle a des sons ou des coups
        for (t in 0 until NB_TRACKS) {
            if ((0 until PADS_PAR_TRACK).any { pads[t * PADS_PAR_TRACK + it].source != null } ||
                sequences.any { s -> s.notes.any { it.pad / PADS_PAR_TRACK == t } }) tracks[t].active = true
        }
        seqCourante = json.optInt("seqCourante", 0).coerceIn(0, NB_SEQ - 1)
        trackActive = json.optInt("trackActive", 0).coerceIn(0, NB_TRACKS - 1)
        json.optJSONArray("tracks")?.let { a ->
            for (t in 0 until minOf(NB_TRACKS, a.length())) {
                val o = a.getJSONObject(t)
                tracks[t].nom = o.optString("nom", "Track ${t + 1}")
                tracks[t].type = o.optInt("type", 0)
                tracks[t].volume = o.optDouble("volume", 1.0).toFloat()
                tracks[t].mute = o.optBoolean("mute", false)
                tracks[t].solo = o.optBoolean("solo", false)
                tracks[t].arme = o.optBoolean("arme", true)
                tracks[t].velocite = o.optDouble("velocite", 1.0).toFloat()
                tracks[t].pan = o.optDouble("pan", 0.0).toFloat()
                tracks[t].envRev = o.optDouble("envRev", 0.0).toFloat()
                tracks[t].envDel = o.optDouble("envDel", 0.0).toFloat()
                val so = o.optJSONObject("synth")
                Synthe.CLES.forEachIndexed { k, c -> tracks[t].synth[k] = so?.optDouble(c, Synthe.DEFAUTS[k].toDouble())?.toFloat() ?: Synthe.DEFAUTS[k] }
                if (so == null) tracks[t].synth[Synthe.SOURCE] = 0f // anciens projets : le keygroup garde son sample
                tracks[t].gamme = o.optInt("gamme", 0)
                tracks[t].tonique = o.optInt("tonique", 0)
                o.optJSONObject("jeu")?.let { j ->
                    val tr = tracks[t]
                    tr.accords = j.optBoolean("accords"); tr.typeAccord = j.optInt("type"); tr.renversement = j.optInt("renv")
                    tr.arp = j.optBoolean("arp"); tr.arpMode = j.optInt("mode"); tr.arpGrille = j.optInt("grille", 24)
                    tr.arpOctaves = j.optInt("oct", 1); tr.arpDuree = j.optDouble("duree", 0.5).toFloat(); tr.arpLatch = j.optBoolean("latch")
                }
                o.optJSONArray("inserts")?.let { ia ->
                    for (k in 0 until minOf(4, ia.length())) {
                        val io = ia.getJSONObject(k)
                        val ins = tracks[t].inserts[k]
                        ins.type = io.optInt("type", 0).coerceIn(0, Inserts.NOMS.lastIndex)
                        ins.actif = io.optBoolean("actif", true)
                        io.optJSONArray("p")?.let { pa -> for (j in 0 until minOf(6, pa.length())) ins.p[j] = pa.getDouble(j).toFloat() }
                    }
                }
                if (o.has("active")) tracks[t].active = o.getBoolean("active")
            }
        }
        json.optJSONArray("song")?.let { so ->
            for (i in 0 until so.length()) {
                val e = so.getJSONArray(i)
                song.add(e.getInt(0).coerceIn(0, NB_SEQ - 1) to e.getInt(1).coerceIn(1, 99))
            }
        }
        json.optJSONArray("mod")?.let { Mod.depuisJson(it, mod) }
        json.optJSONObject("modExtra")?.let { Mod.extraDepuisJson(this, it) }
        json.optJSONArray("looper")?.let { a ->
            for (i in 0 until minOf(a.length(), NB_BOUCLES)) {
                val o = a.getJSONObject(i)
                val b = boucles[i]
                b.volume = o.optDouble("volume", 1.0).toFloat()
                Moteur.looperVolume(i, b.volume)
                val f = o.optString("fichier").takeIf { it.isNotEmpty() }?.let { File(dossierSons, it) }
                if (f != null && f.exists()) {
                    Moteur.looperCharger(i, lireF32(f), o.optInt("mesures"), o.optDouble("bpm", 120.0).toFloat(), o.optBoolean("joue", true))
                    b.fichier = f.name
                    b.version = Moteur.looperEtats()[8 * i + 4].toInt()
                }
            }
        }
        boucleSong = json.optInt("songBoucle", -1)
        changement = json.optInt("changement", 0).coerceIn(0, 2)
        json.optJSONObject("fx")?.let { e ->
            FX_CLES.forEachIndexed { k, cle -> fx[k] = e.optDouble(cle, FX_DEFAUT[k].toDouble()).toFloat() }
        }
    }

    private fun chargerSource(pad: Int, source: String, couche: Int = -1): Boolean {
        val parts = source.split(":")
        if (couche >= 0) {
            val f = File(dossierSons, parts.getOrNull(1) ?: return false)
            if (parts[0] != "fichier" || !f.exists()) return false
            Moteur.chargerCouche(pad, couche, lireF32(f), parts[2].toFloat())
            return true
        }
        return when (parts[0]) {
            "kit" -> { Moteur.chargerSonKit(pad, parts[1].toInt()); true }
            "fichier" -> {
                val f = File(dossierSons, parts[1])
                if (!f.exists()) false else { Moteur.charger(pad, lireF32(f), parts[2].toFloat()); true }
            }
            else -> false
        }
    }

    private fun nomFichier(uri: Uri): String {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { return it.substringBeforeLast('.') }
        }
        return "Son"
    }

    private fun ecrireF32(f: File, d: FloatArray) {
        val bb = ByteBuffer.allocate(d.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        bb.asFloatBuffer().put(d)
        f.writeBytes(bb.array())
    }

    private fun lireF32(f: File): FloatArray {
        val fb = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(fb.remaining()).also { fb.get(it) }
    }
}
