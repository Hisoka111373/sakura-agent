package com.sakura.agent

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.File
import java.nio.ByteOrder

/** JNI entry point of whisper.cpp, compiled into the same library as the chat model. */
class NativeWhisper {
    external fun nativeTranscribe(modelPath: String, samples: FloatArray, language: String, threads: Int): ByteArray
    companion object { init { System.loadLibrary("sakura_llm") } }
}

/** Decodes any audio Android can play into 16 kHz mono floats, the format Whisper expects. */
object AudioDecoder {
    private class Floats { var data = FloatArray(1 shl 16); var size = 0
        fun add(v: Float) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v } }

    fun to16kMono(context: Context, uri: Uri, maxSeconds: Int): Pair<FloatArray, Boolean> {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1; var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { track = i; format = f; break }
            }
            require(track >= 0 && format != null) { "El archivo no tiene pista de audio." }
            extractor.selectTrack(track)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            val mono = Floats()
            var truncated = false
            try {
                codec.configure(format, null, null, 0); codec.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false; var outputDone = false
                while (!outputDone) {
                    if (!inputDone) {
                        val index = codec.dequeueInputBuffer(10_000)
                        if (index >= 0) {
                            val buffer = codec.getInputBuffer(index)!!
                            val read = extractor.readSampleData(buffer, 0)
                            if (read < 0) { codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true }
                            else { codec.queueInputBuffer(index, 0, read, extractor.sampleTime, 0); extractor.advance() }
                        }
                    }
                    val out = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val changed = codec.outputFormat
                            rate = changed.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = changed.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        out >= 0 -> {
                            val buffer = codec.getOutputBuffer(out)!!
                            buffer.position(info.offset); buffer.limit(info.offset + info.size)
                            val shorts = buffer.order(ByteOrder.nativeOrder()).asShortBuffer()
                            while (shorts.remaining() >= channels) {
                                var sum = 0f
                                for (c in 0 until channels) sum += shorts.get() / 32768f
                                mono.add(sum / channels)
                            }
                            codec.releaseOutputBuffer(out, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                            if (mono.size >= maxSeconds * rate) { truncated = true; outputDone = true }
                        }
                    }
                }
            } finally { try { codec.stop() } catch (_: Exception) {}; codec.release() }
            require(mono.size > rate / 2) { "El audio es demasiado corto." }
            val limit = minOf(mono.size, maxSeconds * rate)
            return resample(mono.data, limit, rate) to truncated
        } finally { extractor.release() }
    }

    internal fun resample(input: FloatArray, size: Int, rate: Int, target: Int = 16000): FloatArray {
        if (rate == target) return input.copyOf(size)
        val outSize = (size.toLong() * target / rate).toInt()
        val ratio = rate.toDouble() / target
        return FloatArray(outSize) { i ->
            val from = (i * ratio).toInt().coerceAtMost(size - 1)
            val to = ((i + 1) * ratio).toInt().coerceIn(from + 1, size)
            var sum = 0f
            for (j in from until to) sum += input[j]
            sum / (to - from)
        }
    }
}

object Transcriber {
    /** Best multilingual Whisper the user downloaded: small (better Spanish), then base, then tiny. */
    private val preferred = listOf("ggml-small-q5_1.bin", "ggml-small.bin", "ggml-base.bin", "ggml-base-q5_1.bin", "ggml-tiny.bin")
    const val MAX_SECONDS = 180

    fun modelFile(context: Context): File? {
        val files = File(context.noBackupFilesDir, "downloads").listFiles().orEmpty()
        for (name in preferred) files.firstOrNull { it.isFile && it.extension != "part" && it.name.endsWith(name) }?.let { return it }
        return null
    }

    /** Blocking. Returns the transcript and whether the audio was cut at [MAX_SECONDS]. */
    fun run(context: Context, uri: Uri, language: String = "es"): Pair<String, Boolean> {
        val model = modelFile(context) ?: error("Falta un modelo Whisper.")
        val (pcm, truncated) = AudioDecoder.to16kMono(context, uri, MAX_SECONDS)
        val text = NativeWhisper().nativeTranscribe(model.path, pcm, language, 4).toString(Charsets.UTF_8).trim()
        return text to truncated
    }
}
