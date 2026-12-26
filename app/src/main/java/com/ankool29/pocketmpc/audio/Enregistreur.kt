package com.ankool29.pocketmpc.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.max

/**
 * Sampler : écoute l'entrée (micro ou interface USB) en continu pour le vumètre,
 * et enregistre quand on arme, au passage du seuil.
 */
class Enregistreur {
    companion object {
        const val FREQ = 48000
        const val ARRETE = 0
        const val ARME = 1
        const val ENREGISTRE = 2
        const val FINI = 3
    }

    var etat by mutableIntStateOf(ARRETE)
    var niveau by mutableFloatStateOf(0f) // crête 0..1 (décroît doucement)
    var secondes by mutableFloatStateOf(0f)
    var erreur by mutableStateOf<String?>(null)
    var resultat: FloatArray? = null // stéréo entrelacé, 48 kHz
        private set

    @Volatile private var seuil = 0f
    @Volatile var gain = 1f // gain d'entrée (linéaire)
    @Volatile var canal = 0 // 0 stéréo, 1 gauche seule, 2 droite seule
    @Volatile var monitoring = false
    @Volatile private var maxImages = 30 * FREQ
    @Volatile private var marche = false
    @Volatile private var demandeArme = false
    @Volatile private var demandeStop = false
    private var fil: Thread? = null

    /** Entrées audio disponibles (micro intégré, USB, casque…). */
    fun entrees(ctx: Context): List<AudioDeviceInfo> {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.getDevices(AudioManager.GET_DEVICES_INPUTS).filter {
            it.type in setOf(
                AudioDeviceInfo.TYPE_BUILTIN_MIC, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY, AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            )
        }.distinctBy { it.type to it.productName.toString() }
    }

    fun nomEntree(d: AudioDeviceInfo): String = when (d.type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Micro du téléphone"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Micro du casque"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
        else -> "USB · ${d.productName}"
    }

    /** Démarre l'écoute de l'entrée [entree] (null : micro par défaut). */
    @SuppressLint("MissingPermission")
    fun ecouter(entree: AudioDeviceInfo?) {
        arreterEcoute()
        erreur = null
        marche = true
        fil = Thread {
            var rec: AudioRecord? = null
            try {
                var canaux = 2
                val source = MediaRecorder.AudioSource.UNPROCESSED
                fun ouvrir(c: Int, src: Int): AudioRecord {
                    val cfg = if (c == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
                    val min = AudioRecord.getMinBufferSize(FREQ, cfg, AudioFormat.ENCODING_PCM_FLOAT)
                    return AudioRecord(src, FREQ, cfg, AudioFormat.ENCODING_PCM_FLOAT, max(min * 2, 8192))
                }
                rec = runCatching { ouvrir(2, source) }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                    ?: runCatching { ouvrir(2, MediaRecorder.AudioSource.MIC) }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                    ?: ouvrir(1, MediaRecorder.AudioSource.MIC).also { canaux = 1 }
                if (rec.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("entrée audio indisponible")
                if (entree != null) rec.setPreferredDevice(entree)
                rec.startRecording()
                val tampon = FloatArray(256 * canaux) // petits morceaux : moins de retard pour l'écoute et le looper
                val avant = FloatArray(2 * 2048) // pré-roulement : un peu de son avant le seuil (stéréo)
                var posAvant = 0
                var morceaux = ArrayList<FloatArray>()
                var total = 0
                var crete = 0f
                while (marche) {
                    val n = rec.read(tampon, 0, tampon.size, AudioRecord.READ_BLOCKING)
                    if (n <= 0) continue
                    val images = n / canaux
                    val st = FloatArray(images * 2)
                    var pic = 0f
                    for (i in 0 until images) {
                        val gb = tampon[i * canaux] * gain
                        val db = (if (canaux == 2) tampon[i * canaux + 1] else tampon[i * canaux]) * gain
                        val g = if (canal == 2) db else gb
                        val d = if (canal == 1) gb else db
                        st[2 * i] = g
                        st[2 * i + 1] = d
                        pic = max(pic, max(abs(g), abs(d)))
                    }
                    if (monitoring) Moteur.monitor(st, images)
                    crete = max(pic, crete * 0.96f)
                    niveau = crete
                    if (demandeStop) {
                        demandeStop = false
                        demandeArme = false
                        if (etat == ENREGISTRE) terminer(morceaux, total) else etat = ARRETE
                        morceaux = ArrayList(); total = 0
                        continue
                    }
                    when (etat) {
                        ARME -> if (pic >= seuil) {
                            // On garde le pré-roulement puis ce bloc
                            val pre = FloatArray(avant.size)
                            for (k in avant.indices) pre[k] = avant[(posAvant + k) % avant.size]
                            morceaux = arrayListOf(pre, st)
                            total = pre.size / 2 + images
                            etat = ENREGISTRE
                        }
                        ENREGISTRE -> {
                            morceaux.add(st)
                            total += images
                            secondes = total / FREQ.toFloat()
                            if (total >= maxImages) {
                                terminer(morceaux, total)
                                morceaux = ArrayList(); total = 0
                            }
                        }
                        else -> if (demandeArme) {
                            demandeArme = false
                            secondes = 0f
                            etat = ARME
                            if (seuil <= 0f) { morceaux = arrayListOf(st); total = images; etat = ENREGISTRE }
                        }
                    }
                    for (k in st.indices) { avant[posAvant] = st[k]; posAvant = (posAvant + 1) % avant.size }
                }
            } catch (e: Exception) {
                erreur = e.message ?: "erreur d'enregistrement"
                etat = ARRETE
            } finally {
                runCatching { rec?.stop() }
                rec?.release()
                niveau = 0f
            }
        }.apply { name = "sampler"; start() }
    }

    private fun terminer(morceaux: List<FloatArray>, total: Int) {
        val r = FloatArray(total * 2)
        var p = 0
        for (m in morceaux) { val n = minOf(m.size, r.size - p); System.arraycopy(m, 0, r, p, n); p += n }
        resultat = r
        secondes = total / FREQ.toFloat()
        etat = FINI
    }

    fun armer(seuilLineaire: Float, maxSecondes: Int) {
        seuil = seuilLineaire
        maxImages = maxSecondes * FREQ
        resultat = null
        demandeArme = true
    }

    fun stop() { demandeStop = true }

    fun recommencer() { resultat = null; etat = ARRETE }

    /** Son venu d'ailleurs (rééchantillonnage) : prêt à être édité et gardé. */
    fun deposer(d: FloatArray) {
        resultat = d
        secondes = d.size / 2 / FREQ.toFloat()
        etat = FINI
    }

    fun arreterEcoute() {
        marche = false
        fil?.join(500)
        fil = null
        if (etat != FINI) etat = ARRETE
    }
}

/** Traitements après l'enregistrement. */
object Traitement {
    /** Normalise la crête à -0,3 dB. */
    fun normaliser(d: FloatArray): FloatArray {
        val pic = d.maxOfOrNull { abs(it) } ?: 0f
        if (pic < 1e-5f) return d
        val g = 0.966f / pic
        return FloatArray(d.size) { d[it] * g }
    }

    /** Garde la partie entre [debut] et [fin] (fractions 0..1). */
    fun rogner(d: FloatArray, debut: Float, fin: Float): FloatArray {
        val n = d.size / 2
        val a = (debut.coerceIn(0f, 1f) * n).toInt()
        val b = maxOf(a + 1, (fin.coerceIn(0f, 1f) * n).toInt()).coerceAtMost(n)
        return if (a == 0 && b == n) d else d.copyOfRange(2 * a, 2 * b)
    }

    /** Son à l'envers. */
    fun inverser(d: FloatArray): FloatArray {
        val n = d.size / 2
        return FloatArray(d.size) { k -> d[2 * (n - 1 - k / 2) + k % 2] }
    }

    /** Fondus d'entrée et de sortie, en millisecondes. */
    fun fondus(d: FloatArray, msEntree: Float, msSortie: Float): FloatArray {
        val n = d.size / 2
        val fe = minOf(n, (msEntree * Enregistreur.FREQ / 1000f).toInt())
        val fs = minOf(n, (msSortie * Enregistreur.FREQ / 1000f).toInt())
        if (fe == 0 && fs == 0) return d
        val r = d.copyOf()
        for (i in 0 until fe) { val g = i / fe.toFloat(); r[2 * i] *= g; r[2 * i + 1] *= g }
        for (i in 0 until fs) { val g = i / fs.toFloat(); val j = n - 1 - i; r[2 * j] *= g; r[2 * j + 1] *= g }
        return r
    }

    /** Change la fréquence d'échantillonnage (interpolation linéaire). */
    fun versFreq(d: FloatArray, de: Int, vers: Int): FloatArray {
        if (de == vers || de <= 0) return d
        val n = d.size / 2
        val m = (n.toLong() * vers / de).toInt()
        val r = FloatArray(2 * m)
        for (i in 0 until m) {
            val x = i.toDouble() * de / vers
            val a = x.toInt().coerceAtMost(n - 1)
            val b = (a + 1).coerceAtMost(n - 1)
            val t = (x - a).toFloat()
            r[2 * i] = d[2 * a] + (d[2 * b] - d[2 * a]) * t
            r[2 * i + 1] = d[2 * a + 1] + (d[2 * b + 1] - d[2 * a + 1]) * t
        }
        return r
    }

    /** Coupe le silence (sous [seuil]) à la fin, avec 50 ms de marge. */
    fun couperFin(d: FloatArray, seuil: Float): FloatArray {
        var fin = d.size / 2
        while (fin > 0 && abs(d[2 * fin - 2]) < seuil && abs(d[2 * fin - 1]) < seuil) fin--
        val garde = minOf(d.size / 2, fin + Enregistreur.FREQ / 20)
        return d.copyOf(garde * 2)
    }
}
