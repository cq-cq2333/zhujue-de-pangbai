package cn.zhujuedepangbai.app.asr

import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig

/** 声纹提取：句子级 16 kHz 单声道 PCM 转 embedding。模型文件由 scripts/prepare-speaker.ps1 导入。 */
class SpeakerEngine(modelPath: String) : AutoCloseable {
    // 绝对路径时必须传 null AssetManager，否则 JNI 会把路径当 asset 读取并终止进程。
    private val extractor = SpeakerEmbeddingExtractor(
        null,
        SpeakerEmbeddingExtractorConfig(
            model = modelPath,
            numThreads = 1,
            debug = false,
            provider = "cpu",
        ),
    )

    fun dim(): Int = extractor.dim()

    fun embed(samples: FloatArray, sampleRate: Int = 16_000): FloatArray? {
        if (samples.isEmpty()) return null
        val stream = extractor.createStream()
        return try {
            stream.acceptWaveform(samples, sampleRate)
            stream.inputFinished()
            if (extractor.isReady(stream)) extractor.compute(stream) else null
        } finally {
            stream.release()
        }
    }

    override fun close() {
        extractor.release()
    }
}
