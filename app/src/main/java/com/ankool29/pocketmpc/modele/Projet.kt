package com.ankool29.pocketmpc.modele

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

class PadInfo {
    var nom by mutableStateOf("")
    var source by mutableStateOf<String?>(null) // "kit:3" ou "fichier:<nom>.f32:<fréquence>"
}

/** Le projet en cours : sons des 64 pads, enregistré automatiquement dans le stockage de l'app. */
class Projet(private val ctx: Context) {
    val pads = List(NB_PADS) { PadInfo() }
    var version by mutableIntStateOf(0)
        private set
    @Volatile var pret = false
        private set

    private val dossierSons = File(ctx.filesDir, "sons").apply { mkdirs() }
    private val fichier = File(ctx.filesDir, "projet.json")

    companion object {
        const val NB_PADS = 64
        val NOMS_KIT = listOf(
            "Grosse caisse", "Caisse claire", "Charley fermé", "Charley ouvert",
            "Clap", "Tom grave", "Tom médium", "Tom aigu",
            "Rimshot", "Cloche", "Cymbale", "Shaker",
            "Basse 808", "Bip", "Accord", "Zap",
        )
        private val PARAMS = listOf(
            "debut" to Moteur.DEBUT, "fin" to Moteur.FIN, "volume" to Moteur.VOLUME,
            "pan" to Moteur.PAN, "accord" to Moteur.ACCORD, "mode" to Moteur.MODE,
        )
        fun nomPad(pad: Int) = "${"ABCD"[pad / 16]}${pad % 16 + 1}"
        private fun defaut(param: Int) = if (param == Moteur.FIN || param == Moteur.VOLUME) 1.0 else 0.0
    }

    // ---------- Séquence ----------

    val sequence = Sequenceur()
    var versionSeq by mutableIntStateOf(0)
        private set
    var peutAnnuler by mutableStateOf(false)
        private set
    private var annulation: List<Note>? = null

    /** Envoie la séquence et ses réglages au moteur audio. */
    fun publier() {
        val s = sequence
        val ns = s.notes.filter { it.tick < s.longueur }
        Moteur.publierSequence(
            IntArray(ns.size) { Quantif.swinguer(ns[it].tick.toLong(), s.grille, s.swing).toInt() },
            IntArray(ns.size) { ns[it].pad },
            FloatArray(ns.size) { ns[it].velocite }, IntArray(ns.size) { ns[it].longueur },
            LongArray(ns.size) { ns[it].sauterTour }, FloatArray(ns.size) { ns[it].accord }, s.longueur,
        )
        Moteur.definirSwing(Quantif.uniteSwing(s.grille), s.swing)
        Moteur.definirTempo(s.bpm)
        Moteur.definirMetronome(s.metronome)
        versionSeq++
    }

    fun modifierSequence(memoriser: Boolean = false, action: Sequenceur.() -> Unit) {
        if (memoriser) memoriserPourAnnuler()
        sequence.action()
        publier()
    }

    fun memoriserPourAnnuler() {
        annulation = sequence.notes.map { it.copy() }
        peutAnnuler = true
    }

    fun annuler() {
        val a = annulation ?: return
        sequence.notes.clear()
        sequence.notes.addAll(a)
        annulation = null
        peutAnnuler = false
        publier()
    }

    fun basculerPas(pad: Int, pas: Int): Boolean = sequence.basculerPas(pad, pas).also { publier() }

    /** Intègre les frappes enregistrées par le moteur (voir Moteur.lireEnregistrements). */
    fun integrerEnregistrements(f: LongArray, decalage: Int, grilleRepeat: Int) {
        for (i in 0 until f.size / 6 * 6 step 6) {
            val tick = f[i].toInt()
            val pad = f[i + 1].toInt()
            val vel = f[i + 2] / 1000f
            val tour = f[i + 3]
            val accord = f[i + 4] / 100f
            when {
                f[i + 2] < 0 -> sequence.relacher(tick, tour, pad, decalage)
                f[i + 5] == 1L -> sequence.ajouterFrappeExacte(tick, pad, vel, accord, maxOf(1, grilleRepeat / 2))
                else -> sequence.ajouterFrappe(tick, tour, pad, vel, decalage, accord)
            }
        }
        publier()
    }

    suspend fun ouvrir() = withContext(Dispatchers.IO) {
        try {
            if (fichier.exists()) restaurer(JSONObject(fichier.readText())) else kitUsine()
        } catch (e: Exception) {
            kitUsine()
        }
        pret = true
        version++
        publier()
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

    fun vider(pad: Int) {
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
            val dst = banque * 16 + i
            Moteur.copier(src, dst, a, b)
            pads[dst].nom = "$base ${i + 1}"
            pads[dst].source = source
        }
        version++
    }

    fun enregistrer() {
        if (!pret) return
        val tab = JSONArray()
        for (p in 0 until NB_PADS) {
            val o = JSONObject().put("nom", pads[p].nom).put("source", pads[p].source ?: JSONObject.NULL)
            for ((cle, param) in PARAMS) o.put(cle, Moteur.lire(p, param).toDouble())
            tab.put(o)
        }
        val s = sequence
        val notes = JSONArray()
        for (n in s.notes) notes.put(JSONArray().put(n.tick).put(n.pad).put(n.velocite.toDouble()).put(n.longueur).put(n.accord.toDouble()))
        val seq = JSONObject().put("bpm", s.bpm.toDouble()).put("mesures", s.mesures).put("grille", s.grille)
            .put("swing", s.swing).put("metronome", s.metronome).put("decompte", s.decompte).put("notes", notes)
        fichier.writeText(JSONObject().put("version", 2).put("pads", tab).put("sequence", seq).toString())
        val utilises = pads.mapNotNull { it.source }.filter { it.startsWith("fichier:") }.map { it.split(":")[1] }.toSet()
        dossierSons.listFiles()?.forEach { if (it.name !in utilises) it.delete() }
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
            } else {
                if (!chargerSource(p, source)) continue
                dejaCharges[source] = p
            }
            pads[p].nom = o.optString("nom")
            pads[p].source = source
            for ((cle, param) in PARAMS) Moteur.regler(p, param, o.optDouble(cle, defaut(param)).toFloat())
        }
        json.optJSONObject("sequence")?.let { js ->
            val s = sequence
            s.bpm = js.optDouble("bpm", 120.0).toFloat()
            s.mesures = js.optInt("mesures", 2)
            s.grille = js.optInt("grille", 24)
            s.swing = js.optInt("swing", 50)
            s.metronome = js.optBoolean("metronome", true)
            s.decompte = js.optBoolean("decompte", false)
            val n = js.optJSONArray("notes") ?: return@let
            for (i in 0 until n.length()) {
                val a = n.getJSONArray(i)
                s.notes.add(Note(a.getInt(0), a.getInt(1), a.getDouble(2).toFloat(), a.getInt(3), -1, a.optDouble(4, 0.0).toFloat()))
            }
        }
    }

    private fun chargerSource(pad: Int, source: String): Boolean {
        val parts = source.split(":")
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
