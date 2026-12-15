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

    suspend fun ouvrir() = withContext(Dispatchers.IO) {
        try {
            if (fichier.exists()) restaurer(JSONObject(fichier.readText())) else kitUsine()
        } catch (e: Exception) {
            kitUsine()
        }
        pret = true
        version++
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
        fichier.writeText(JSONObject().put("version", 1).put("pads", tab).toString())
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
