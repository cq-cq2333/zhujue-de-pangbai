package cn.zhujuedepangbai.app.asr

import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File

data class RecognitionUpdate(val partial: String, val finalized: String?)

/** Accepts mono 16 kHz PCM normalized to [-1, 1]. One instance owns one recording. */
class StreamingChineseRecognizer(modelDir: File) : AutoCloseable {
    private val recognizer = OnlineRecognizer(
        config = OnlineRecognizerConfig(
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = modelDir.model("encoder-epoch-99-avg-1.int8.onnx", 15_366_685),
                    decoder = modelDir.model("decoder-epoch-99-avg-1.onnx", 7_509_745),
                    joiner = modelDir.model("joiner-epoch-99-avg-1.int8.onnx", 1_795_562),
                ),
                tokens = modelDir.model("tokens.txt", 48_697),
                modelType = "zipformer",
                provider = "cpu",
                numThreads = 2,
            ),
        ),
    )
    private val stream = try {
        recognizer.createStream()
    } catch (error: Throwable) {
        recognizer.release()
        throw error
    }
    private var closed = false
    private var finished = false

    @Synchronized
    fun accept(samples: FloatArray): RecognitionUpdate {
        check(!closed && !finished)
        stream.acceptWaveform(samples, SAMPLE_RATE)
        val text = decodeAvailable()
        if (recognizer.isEndpoint(stream)) {
            recognizer.reset(stream)
            return RecognitionUpdate("", text.ifEmpty { null })
        }
        return RecognitionUpdate(text, null)
    }

    @Synchronized
    fun finish(): RecognitionUpdate {
        check(!closed)
        if (finished) return RecognitionUpdate("", null)
        finished = true
        // Supply the right context for the last word when recording stops mid-utterance.
        stream.acceptWaveform(FloatArray(SAMPLE_RATE / 2), SAMPLE_RATE)
        stream.inputFinished()
        return RecognitionUpdate("", decodeAvailable().ifEmpty { null })
    }

    private fun decodeAvailable(): String {
        while (recognizer.isReady(stream)) recognizer.decode(stream)
        return recognizer.getResult(stream).text.trim()
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        stream.release()
        recognizer.release()
    }

    companion object {
        private const val SAMPLE_RATE = 16_000

        private fun File.model(name: String, bytes: Long): String {
            val file = resolve(name)
            require(file.isFile && file.length() == bytes) { "请先导入完整的中文语音模型。" }
            return file.absolutePath
        }
    }
}
