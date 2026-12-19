package com.ankool29.pocketmpc.modele

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.ankool29.pocketmpc.audio.Moteur
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Export vers la MPC (OS 3.x) :
 * - projet complet : fichier .xpj (JSON compressé, format « ACVS ») et dossier « <nom>_[ProjectData] » avec les sons ;
 *   les tracks drum deviennent des programmes de batterie avec leurs notes, les tracks keygroup (synthés)
 *   deviennent des pistes audio rendues séquence par séquence.
 * - kit seul : programme de batterie .xpm (format XML de la MPC) et ses sons, pour un projet MPC existant.
 * Le projet est construit à partir d'un modèle tiré d'un vrai projet MPC (assets/mpc/modele.json.gz).
 */
class ExportMpc(private val ctx: Context, private val projet: Projet) {
    private val r = ctx.contentResolver
    private val modele: JSONObject by lazy {
        JSONObject(GZIPInputStream(ctx.assets.open("mpc/modele.json.gz")).bufferedReader().use { it.readText() })
    }
    private fun copie(o: JSONObject) = JSONObject(o.toString())

    data class Resultat(val ok: Boolean, val message: String)

    // ---------- Fichiers dans le dossier choisi ----------

    private fun racine(arbre: Uri) = DocumentsContract.buildDocumentUriUsingTree(arbre, DocumentsContract.getTreeDocumentId(arbre))

    private fun noms(dossier: Uri): Set<String> {
        val enfants = DocumentsContract.buildChildDocumentsUriUsingTree(dossier, DocumentsContract.getDocumentId(dossier))
        val res = HashSet<String>()
        r.query(enfants, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c -> while (c.moveToNext()) res.add(c.getString(0)) }
        return res
    }

    private fun taille(doc: Uri): Long = r.query(doc, arrayOf(Document.COLUMN_SIZE), null, null, null)?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L

    /** Écrit un WAV avec la fonction du moteur ; renvoie (nom, images) ou null. */
    private fun wav(dossier: Uri, nom: String, ecrire: (Int) -> Boolean): Pair<String, Int>? {
        val doc = DocumentsContract.createDocument(r, dossier, "audio/wav", "$nom.wav") ?: return null
        val pfd = r.openFileDescriptor(doc, "w") ?: return null
        if (!ecrire(pfd.detachFd())) return null
        val images = ((taille(doc) - 44) / 4).toInt().coerceAtLeast(1)
        return "$nom.wav" to images
    }

    companion object {
        /** Noms sûrs pour la carte de la MPC : lettres et chiffres ASCII, espace, tiret, tiret bas. */
        fun propre(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "").replace(Regex("[^A-Za-z0-9 _-]"), "_").trim().ifBlank { "Pocket" }.take(40)
    }

    private fun padsSonores(t: Int) = (0 until Projet.PADS_PAR_TRACK).filter { projet.pads[t * Projet.PADS_PAR_TRACK + it].source != null }

    // ---------- Projet complet (.xpj) ----------

    fun exporterProjet(arbre: Uri, avance: (String) -> Unit): Resultat {
        val dossier = racine(arbre)
        val existants = noms(dossier)
        var nom = propre(projet.nom)
        var k = 2
        while ("$nom.xpj" in existants || "${nom}_[ProjectData]" in existants) nom = propre(projet.nom).take(36) + " " + k++
        val data = copie(modele.getJSONObject("data"))
        val donnees = DocumentsContract.createDocument(r, dossier, Document.MIME_TYPE_DIR, "${nom}_[ProjectData]")
            ?: return Resultat(false, "Impossible de créer le dossier du projet.")
        val echantillons = JSONArray()
        fun ajouterEchantillon(fichier: String, liste: JSONArray) {
            val e = copie(modele.getJSONObject("echantillon"))
            e.put("name", fichier.removeSuffix(".wav")).put("path", fichier)
            e.getJSONObject("metadata").put("tempo", projet.sequences[projet.seqCourante].bpm.toDouble()).put("rootNote", 60).put("tune", 0.0)
            liste.put(e)
            echantillons.put(copie(e))
        }

        val seqs = (0 until Projet.NB_SEQ).filter { s -> s == projet.seqCourante || projet.sequences[s].notes.isNotEmpty() }
        val noteForPad = modele.getJSONObject("pisteDrum").getJSONObject("program").getJSONObject("padNoteMap").getJSONObject("noteForPad")
        val tracks = JSONArray()
        val clipsParSeq = seqs.associateWith { ArrayList<Pair<String, JSONObject>>() }
        val utilises = HashSet<String>()
        fun nomUnique(n: String): String { var x = n; var i = 2; while (x in utilises) x = "$n $i".also { i++ }; utilises.add(x); return x }

        for (t in projet.tracksActives) {
            val tr = projet.tracks[t]
            if (tr.type == 0) {
                // ----- Batterie : programme drum de 128 pads, les 64 de la track en tête
                val nomT = nomUnique(propre(tr.nom))
                avance("Sons de $nomT…")
                val piste = copie(modele.getJSONObject("pisteDrum"))
                piste.put("name", nomT)
                val prog = piste.getJSONObject("program")
                prog.put("name", nomT)
                val liste = JSONArray()
                val instruments = JSONArray()
                val vide = modele.getJSONObject("instrVide").toString()
                for (pad in 0 until 128) {
                    val ins = JSONObject(vide)
                    if (pad < Projet.PADS_PAR_TRACK && projet.pads[t * Projet.PADS_PAR_TRACK + pad].source != null) {
                        val p = t * Projet.PADS_PAR_TRACK + pad
                        val f = wav(donnees, propre("$nomT ${Projet.nomPad(p)} ${projet.pads[p].nom}")) { fd -> Moteur.exporterPad(fd, p) }
                        if (f != null) {
                            val couche = ins.getJSONArray("layersv").getJSONObject(0)
                            couche.put("active", true).put("sampleName", f.first.removeSuffix(".wav")).put("sampleFile", f.first)
                                .put("pitch", 0.0).put("coarseTune", 0).put("fineTune", 0).put("sampleStart", 0).put("sampleEnd", 0)
                            couche.optJSONObject("sliceInfo")?.put("Start", 0)?.put("End", f.second)
                            ajouterEchantillon(f.first, liste)
                        }
                    }
                    instruments.put(ins)
                }
                prog.getJSONObject("drum").put("instruments", instruments)
                prog.put("samples", liste)
                tracks.put(piste)
                for (s in seqs) {
                    val sq = projet.sequences[s]
                    val ev = JSONArray()
                    val modeleNote = modele.getJSONObject("evNote").toString()
                    for (n in sq.notes.sortedBy { it.tick }) {
                        if (n.pad / Projet.PADS_PAR_TRACK != t) continue
                        val local = n.pad % Projet.PADS_PAR_TRACK
                        val e = JSONObject(modeleNote)
                        e.put("time", n.tick.toLong() * 10).put("invented", false)
                        e.getJSONObject("note").put("note", noteForPad.optInt("value$local", 36 + local))
                            .put("velocity", n.velocite.coerceIn(0.01f, 1f).toDouble()).put("length", (n.longueur * 10).coerceAtLeast(1))
                            .put("probability", (n.proba * 100).toInt().coerceIn(0, 100)).put("ratchet", n.ratchet.coerceIn(1, 8))
                        ev.put(e)
                    }
                    clipsParSeq[s]!!.add(nomT to clip("clipDrum", nomT, sq.longueur, ev))
                }
            } else {
                // ----- Synthé (keygroup) : une piste audio, rendue pour chaque séquence
                val nomT = nomUnique(propre(tr.nom))
                val piste = copie(modele.getJSONObject("pisteAudio"))
                piste.put("name", nomT)
                piste.getJSONObject("program").put("name", nomT)
                val liste = JSONArray()
                for (s in seqs) {
                    val sq = projet.sequences[s]
                    val ev = JSONArray()
                    if (sq.notes.any { it.pad / Projet.PADS_PAR_TRACK == t }) {
                        avance("Rendu de $nomT, séquence ${s + 1}…")
                        val f = wav(donnees, propre("$nomT Seq${s + 1}")) { fd -> Moteur.exporterTrack(fd, s, t) }
                        if (f != null) {
                            ajouterEchantillon(f.first, liste)
                            val e = copie(modele.getJSONObject("evAudio"))
                            e.put("time", 0)
                            val a = e.getJSONObject("audio")
                            a.getJSONObject("sample").put("name", f.first.removeSuffix(".wav")).put("path", f.first)
                                .getJSONObject("metadata").put("tempo", sq.bpm.toDouble())
                            a.put("name", f.first.removeSuffix(".wav")).put("tempo", sq.bpm.toDouble()).put("volume", 1.0)
                                .put("sliceStart", 0).put("sliceEnd", f.second).put("warpEnable", false)
                                .put("length", sq.longueur.toLong() * 10)
                            ev.put(e)
                        }
                    }
                    clipsParSeq[s]!!.add(nomT to clip("clipAudio", nomT, sq.longueur, ev))
                }
                piste.getJSONObject("program").put("samples", liste)
                tracks.put(piste)
            }
        }
        if (tracks.length() == 0) return Resultat(false, "Aucune track à exporter.")

        // Pistes internes de la MPC (sous-mixages, retours, sorties)
        val fixes = modele.getJSONArray("pistesFixes")
        for (i in 0 until fixes.length()) tracks.put(copie(fixes.getJSONObject(i)))
        data.put("tracks", tracks)
        data.put("samples", echantillons)

        // Séquences
        val sequences = JSONArray()
        val clipsFixes = modele.getJSONObject("clipsFixes")
        for ((index, s) in seqs.withIndex()) {
            val sq = projet.sequences[s]
            val pulses = sq.longueur.toLong() * 10
            val e = copie(modele.getJSONObject("sequence"))
            e.put("key", index)
            val v = e.getJSONObject("value")
            v.put("name", if (sq.nom.isBlank()) "Sequence ${"%02d".format(s + 1)}" else propre(sq.nom))
                .put("bpm", sq.bpm.toDouble()).put("lengthBars", sq.mesures).put("loopStartBar", 0).put("loopEndBar", sq.mesures).put("loop", true)
                .put("lengthPulses", pulses).put("loopStartPulses", 0).put("loopEndPulses", pulses).put("autoSelectTrackIndex", 0)
            val clips = ArrayList(clipsParSeq[s]!!)
            for (nomF in clipsFixes.keys()) clips.add(nomF to copie(clipsFixes.getJSONObject(nomF)).also { c ->
                c.put("endPulses", pulses).put("loopEndPulses", pulses)
            })
            val carte = JSONArray()
            for ((n, c) in clips.sortedBy { it.first }) carte.put(JSONObject().put("key", n).put("value", c))
            v.put("trackClipMaps", JSONArray().put(carte))
            sequences.put(e)
        }
        data.put("sequences", sequences)

        // Lecteur de clips : une entrée par piste
        val transport = JSONArray()
        val tousNoms = (0 until tracks.length()).map { tracks.getJSONObject(it).getString("name") }.sorted()
        for (n in tousNoms) transport.put(JSONObject().put("key", n).put("value", JSONArray().put(JSONObject().put("key", 0).put("value", 0))))
        data.getJSONObject("clipPlayerData").put("trackClipTransportMap", transport)
        data.put("currentTrackIndex", 0)
        data.put("masterTempo", projet.sequences[projet.seqCourante].bpm.toDouble())

        // Fichier .xpj : en-tête texte puis JSON, le tout compressé en gzip
        avance("Écriture du projet…")
        val xpj = DocumentsContract.createDocument(r, dossier, "application/octet-stream", "$nom.xpj") ?: return Resultat(false, "Impossible d'écrire le .xpj.")
        r.openOutputStream(xpj)?.use { o ->
            GZIPOutputStream(o).bufferedWriter().use { w ->
                w.write(modele.getString("entete"))
                w.write(JSONObject().put("data", data).toString())
            }
        } ?: return Resultat(false, "Impossible d'écrire le .xpj.")
        return Resultat(true, "Projet « $nom » exporté : ${tracks.length() - fixes.length()} tracks, ${seqs.size} séquence(s), ${echantillons.length()} sons.")
    }

    private fun clip(type: String, nom: String, longueur: Int, ev: JSONArray): JSONObject {
        val c = copie(modele.getJSONObject(type))
        val pulses = longueur.toLong() * 10
        c.put("name", nom).put("startPulses", 0).put("endPulses", pulses).put("loopStartPulses", 0).put("loopEndPulses", pulses).put("loop", true)
        c.getJSONObject("eventList").put("events", ev)
        return c
    }

    // ---------- Kit seul (.xpm XML) ----------

    fun exporterKit(arbre: Uri, t: Int): Resultat {
        val dossier = racine(arbre)
        val tr = projet.tracks[t]
        if (tr.type != 0) return Resultat(false, "La track active n'est pas un kit de batterie.")
        val pads = padsSonores(t)
        if (pads.isEmpty()) return Resultat(false, "Aucun son dans ce kit.")
        val existants = noms(dossier)
        var nom = propre(tr.nom)
        var k = 2
        while ("$nom.xpm" in existants) nom = propre(tr.nom).take(36) + " " + k++
        val fichiers = HashMap<Int, String>()
        for (pad in pads) {
            val p = t * Projet.PADS_PAR_TRACK + pad
            wav(dossier, propre("$nom ${Projet.nomPad(p)} ${projet.pads[p].nom}")) { fd -> Moteur.exporterPad(fd, p) }?.let { fichiers[pad] = it.first }
        }
        val x = StringBuilder()
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<MPCVObject>\n")
        x.append("  <Version>\n    <File_Version>2.1</File_Version>\n    <Application>MPC-V</Application>\n")
        x.append("    <Application_Version>2.10.0.1</Application_Version>\n    <Platform>Linux</Platform>\n  </Version>\n")
        x.append("  <Program type=\"Drum\">\n    <ProgramName>").append(esc(nom)).append("</ProgramName>\n")
        x.append("    <Pitch>0.000000</Pitch>\n    <TuneCoarse>0</TuneCoarse>\n    <TuneFine>0</TuneFine>\n    <Mono>False</Mono>\n    <Program_Polyphony>64</Program_Polyphony>\n")
        x.append("    <Instruments>\n")
        for (i in 0 until 128) {
            val f = fichiers[i]
            x.append("      <Instrument number=\"").append(i + 1).append("\">\n")
            x.append("        <Volume>1.000000</Volume>\n        <Pan>0.500000</Pan>\n        <TuneCoarse>0</TuneCoarse>\n        <TuneFine>0</TuneFine>\n")
            x.append("        <Mono>False</Mono>\n        <Polyphony>1</Polyphony>\n        <TriggerMode>2</TriggerMode>\n        <MuteGroup>0</MuteGroup>\n")
            x.append("        <Layers>\n")
            for (l in 1..4) {
                val actif = l == 1 && f != null
                x.append("          <Layer number=\"").append(l).append("\">\n")
                x.append("            <Active>").append(if (actif) "True" else "False").append("</Active>\n")
                x.append("            <Volume>1.000000</Volume>\n            <Pan>0.500000</Pan>\n            <Pitch>0.000000</Pitch>\n")
                x.append("            <TuneCoarse>0</TuneCoarse>\n            <TuneFine>0</TuneFine>\n            <VelStart>").append(if (actif) 0 else 0).append("</VelStart>\n")
                x.append("            <VelEnd>127</VelEnd>\n            <SampleStart>0</SampleStart>\n            <SampleEnd>0</SampleEnd>\n")
                x.append("            <Loop>False</Loop>\n            <LoopStart>0</LoopStart>\n            <LoopEnd>0</LoopEnd>\n            <Direction>0</Direction>\n")
                x.append("            <Offset>0</Offset>\n            <SliceIndex>128</SliceIndex>\n            <RootNote>0</RootNote>\n            <KeyTrack>False</KeyTrack>\n")
                x.append("            <SampleName>").append(if (actif) esc(f!!.removeSuffix(".wav")) else "").append("</SampleName>\n")
                x.append("            <SampleFile>").append(if (actif) esc(f!!) else "").append("</SampleFile>\n")
                x.append("          </Layer>\n")
            }
            x.append("        </Layers>\n      </Instrument>\n")
        }
        x.append("    </Instruments>\n    <PadNoteMap>\n")
        for (i in 0 until 128) x.append("      <PadNote number=\"").append(i + 1).append("\">\n        <Note>").append(36 + i).append("</Note>\n      </PadNote>\n")
        x.append("    </PadNoteMap>\n  </Program>\n</MPCVObject>\n")
        val doc = DocumentsContract.createDocument(r, dossier, "application/xml", "$nom.xpm") ?: return Resultat(false, "Impossible d'écrire le .xpm.")
        r.openOutputStream(doc)?.use { it.write(x.toString().toByteArray()) } ?: return Resultat(false, "Impossible d'écrire le .xpm.")
        return Resultat(true, "Kit « $nom » exporté : ${fichiers.size} sons et $nom.xpm.")
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
