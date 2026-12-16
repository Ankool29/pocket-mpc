package com.ankool29.pocketmpc.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder

/** Décode un fichier audio (WAV, MP3, FLAC, OGG, M4A…) en flottants stéréo entrelacés. */
object Decodeur {
    private const val MAX_SECONDES = 120

    fun decoder(ctx: Context, uri: Uri, maxSecondes: Int = MAX_SECONDES): Pair<FloatArray, Int> {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, uri, null)
            val piste = (0 until ex.trackCount).firstOrNull {
                ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IllegalArgumentException("aucune piste audio dans ce fichier")
            ex.selectTrack(piste)
            val fmt = ex.getTrackFormat(piste)
            var freq = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var canaux = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var flottant = false

            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()
            var sortie = FloatArray(1 shl 20)
            var n = 0
            val info = MediaCodec.BufferInfo()
            var finEntree = false
            var fini = false
            try {
                while (!fini) {
                    if (!finEntree) {
                        val i = codec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val tampon = codec.getInputBuffer(i)!!
                            val taille = ex.readSampleData(tampon, 0)
                            if (taille < 0) {
                                codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                finEntree = true
                            } else {
                                codec.queueInputBuffer(i, 0, taille, ex.sampleTime, 0)
                                ex.advance()
                            }
                        }
                    }
                    val o = codec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f = codec.outputFormat
                        freq = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        canaux = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        flottant = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    } else if (o >= 0) {
                        val b = codec.getOutputBuffer(o)!!
                        b.position(info.offset)
                        b.limit(info.offset + info.size)
                        val ordonne = b.slice().order(ByteOrder.LITTLE_ENDIAN)
                        val brut = if (flottant) {
                            val fb = ordonne.asFloatBuffer()
                            FloatArray(fb.remaining()).also { fb.get(it) }
                        } else {
                            val sb = ordonne.asShortBuffer()
                            FloatArray(sb.remaining()) { sb.get() / 32768f }
                        }
                        val images = brut.size / canaux
                        if (n + images * 2 > sortie.size) sortie = sortie.copyOf(maxOf(sortie.size * 2, n + images * 2))
                        for (i in 0 until images) {
                            val g = brut[i * canaux]
                            val d = if (canaux > 1) brut[i * canaux + 1] else g
                            sortie[n++] = g
                            sortie[n++] = d
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || n / 2 > maxSecondes * freq) fini = true
                    }
                }
            } finally {
                codec.stop()
                codec.release()
            }
            if (n == 0) throw IllegalArgumentException("fichier vide ou illisible")
            return sortie.copyOf(n) to freq
        } finally {
            ex.release()
        }
    }
}
