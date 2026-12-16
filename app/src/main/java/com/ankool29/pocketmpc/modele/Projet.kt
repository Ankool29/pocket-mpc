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

class PadInfo {
    var nom by mutableStateOf("")
    var source by mutableStateOf<String?>(null) // "kit:3" ou "fichier:<nom>.f32:<fréquence>"
}

/** Le projet en cours : 64 pads, 8 séquences, le Song et les effets, enregistré dans le stockage de l'app. */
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
        const val NB_SEQ = 8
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
        )
        val FX_DEFAUT = listOf(0.6f, 0.5f, 72f, 0.35f, 0.8f)
        private val FX_CLES = listOf("taille", "amorti", "delai", "retour", "volume")
        fun nomPad(pad: Int) = "${"ABCD"[pad / 16]}${pad % 16 + 1}"
        private fun defaut(param: Int) = when (param) {
            Moteur.FIN, Moteur.VOLUME, Moteur.FILTRE -> 1.0
            else -> 0.0
        }
    }

    // ---------- Séquences ----------

    val sequences = List(NB_SEQ) { Sequenceur() }
    var seqCourante by mutableIntStateOf(0)
        private set
    val sequence get() = sequences[seqCourante]
    var versionSeq by mutableIntStateOf(0)
        private set
    var peutAnnuler by mutableStateOf(false)
        private set
    private var annulation: Pair<Int, List<Note>>? = null

    /** Envoie une séquence et ses réglages au moteur audio. */
    fun publier(i: Int = seqCourante) {
        val s = sequences[i]
        val ns = s.notes.filter { it.tick < s.longueur }
        Moteur.publierSequence(
            i,
            IntArray(ns.size) { Quantif.swinguer(ns[it].tick.toLong(), s.grille, s.swing).toInt() },
            IntArray(ns.size) { ns[it].pad }, FloatArray(ns.size) { ns[it].velocite },
            IntArray(ns.size) { ns[it].longueur }, LongArray(ns.size) { ns[it].sauterTour },
            FloatArray(ns.size) { ns[it].accord }, s.longueur, s.bpm, Quantif.uniteSwing(s.grille), s.swing,
        )
        if (i == seqCourante) Moteur.definirMetronome(s.metronome)
        versionSeq++
    }

    private fun publierTout() {
        for (i in 0 until NB_SEQ) publier(i)
        Moteur.choisirSequence(seqCourante)
        publierSong()
        for (k in fx.indices) Moteur.reglerFx(k, fx[k])
    }

    /** Change de séquence ; pendant la lecture, le changement se fait en fin de boucle. */
    fun changerSequence(i: Int) {
        seqCourante = i
        annulation = null
        peutAnnuler = false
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
        annulation = seqCourante to sequence.notes.map { it.copy() }
        peutAnnuler = true
    }

    fun annuler() {
        val (i, a) = annulation ?: return
        sequences[i].notes.clear()
        sequences[i].notes.addAll(a)
        annulation = null
        peutAnnuler = false
        publier(i)
    }

    fun basculerPas(pad: Int, pas: Int): Boolean = sequence.basculerPas(pad, pas).also { publier() }

    /** Intègre les frappes enregistrées par le moteur (voir Moteur.lireEnregistrements). */
    fun integrerEnregistrements(f: LongArray, decalage: Int, grilleRepeat: Int) {
        val touchees = HashSet<Int>()
        for (i in 0 until f.size / 7 * 7 step 7) {
            val idx = f[i + 6].toInt().coerceIn(0, NB_SEQ - 1)
            val s = sequences[idx]
            val tick = f[i].toInt()
            val pad = f[i + 1].toInt()
            val vel = f[i + 2] / 1000f
            val tour = f[i + 3]
            val accord = f[i + 4] / 100f
            when {
                f[i + 2] < 0 -> s.relacher(tick, tour, pad, decalage)
                f[i + 5] == 1L -> s.ajouterFrappeExacte(tick, pad, vel, accord, maxOf(1, grilleRepeat / 2))
                else -> s.ajouterFrappe(tick, tour, pad, vel, decalage, accord)
            }
            touchees.add(idx)
        }
        touchees.forEach { publier(it) }
    }

    // ---------- Song ----------

    val song = mutableStateListOf<Pair<Int, Int>>() // (séquence, répétitions)
    var modeSong by mutableStateOf(false)
        private set

    private fun publierSong() {
        Moteur.publierSong(IntArray(song.size) { song[it].first }, IntArray(song.size) { song[it].second })
        Moteur.definirModeSong(modeSong)
    }

    fun basculerModeSong() {
        modeSong = !modeSong
        Moteur.definirModeSong(modeSong)
    }

    fun ajouterEtape(seq: Int) { song.add(seq to 1); publierSong() }
    fun retirerEtape(i: Int) { song.removeAt(i); publierSong() }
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
        try {
            if (fichier.exists()) restaurer(JSONObject(fichier.readText())) else kitUsine()
        } catch (e: Exception) {
            kitUsine()
        }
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

    // ---------- Export ----------

    /** Exporte la séquence courante ([tours] boucles) ou le Song en WAV. */
    suspend fun exporterWav(uri: Uri, song: Boolean, tours: Int): Boolean = withContext(Dispatchers.IO) {
        val pfd = ctx.contentResolver.openFileDescriptor(uri, "w") ?: return@withContext false
        Moteur.exporterWav(pfd.detachFd(), song, tours)
    }

    /** Exporte chaque pad de la [banque] en WAV (début, fin, accord, volume et filtre appliqués) dans le dossier choisi. */
    suspend fun exporterBanque(arbre: Uri, banque: Int): Int = withContext(Dispatchers.IO) {
        val r = ctx.contentResolver
        val dossier = DocumentsContract.buildDocumentUriUsingTree(arbre, DocumentsContract.getTreeDocumentId(arbre))
        var n = 0
        for (i in 0 until 16) {
            val p = banque * 16 + i
            if (pads[p].source == null) continue
            val nom = "${"ABCD"[banque]}${(i + 1).toString().padStart(2, '0')} ${pads[p].nom}"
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

    fun enregistrer() {
        if (!pret) return
        val tab = JSONArray()
        for (p in 0 until NB_PADS) {
            val o = JSONObject().put("nom", pads[p].nom).put("source", pads[p].source ?: JSONObject.NULL)
            for ((cle, param) in PARAMS) o.put(cle, Moteur.lire(p, param).toDouble())
            tab.put(o)
        }
        val seqs = JSONArray()
        for (s in sequences) seqs.put(versJson(s))
        val so = JSONArray()
        for ((s, r) in song) so.put(JSONArray().put(s).put(r))
        val effets = JSONObject()
        FX_CLES.forEachIndexed { k, cle -> effets.put(cle, fx[k].toDouble()) }
        fichier.writeText(
            JSONObject().put("version", 3).put("pads", tab).put("sequences", seqs)
                .put("seqCourante", seqCourante).put("song", so).put("fx", effets).toString(),
        )
        val utilises = pads.mapNotNull { it.source }.filter { it.startsWith("fichier:") }.map { it.split(":")[1] }.toSet()
        dossierSons.listFiles()?.forEach { if (it.name !in utilises) it.delete() }
    }

    private fun versJson(s: Sequenceur): JSONObject {
        val notes = JSONArray()
        for (n in s.notes) notes.put(JSONArray().put(n.tick).put(n.pad).put(n.velocite.toDouble()).put(n.longueur).put(n.accord.toDouble()))
        return JSONObject().put("bpm", s.bpm.toDouble()).put("mesures", s.mesures).put("grille", s.grille)
            .put("swing", s.swing).put("clic", s.metronome).put("decompte", s.decompte).put("notes", notes)
    }

    private fun depuisJson(js: JSONObject, s: Sequenceur) {
        s.bpm = js.optDouble("bpm", 120.0).toFloat()
        s.mesures = js.optInt("mesures", 2)
        s.grille = js.optInt("grille", 24)
        s.swing = js.optInt("swing", 50)
        s.metronome = if (js.has("clic")) js.optInt("clic", 1) else if (js.optBoolean("metronome", true)) 1 else 0
        s.decompte = js.optBoolean("decompte", false)
        val n = js.optJSONArray("notes") ?: return
        for (i in 0 until n.length()) {
            val a = n.getJSONArray(i)
            s.notes.add(Note(a.getInt(0), a.getInt(1), a.getDouble(2).toFloat(), a.getInt(3), -1, a.optDouble(4, 0.0).toFloat()))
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
            } else {
                if (!chargerSource(p, source)) continue
                dejaCharges[source] = p
            }
            pads[p].nom = o.optString("nom")
            pads[p].source = source
            for ((cle, param) in PARAMS) Moteur.regler(p, param, o.optDouble(cle, defaut(param)).toFloat())
        }
        val seqs = json.optJSONArray("sequences")
        if (seqs != null) {
            for (i in 0 until minOf(NB_SEQ, seqs.length())) depuisJson(seqs.getJSONObject(i), sequences[i])
        } else {
            json.optJSONObject("sequence")?.let { depuisJson(it, sequences[0]) } // ancien format
        }
        seqCourante = json.optInt("seqCourante", 0).coerceIn(0, NB_SEQ - 1)
        json.optJSONArray("song")?.let { so ->
            for (i in 0 until so.length()) {
                val e = so.getJSONArray(i)
                song.add(e.getInt(0).coerceIn(0, NB_SEQ - 1) to e.getInt(1).coerceIn(1, 99))
            }
        }
        json.optJSONObject("fx")?.let { e ->
            FX_CLES.forEachIndexed { k, cle -> fx[k] = e.optDouble(cle, FX_DEFAUT[k].toDouble()).toFloat() }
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
