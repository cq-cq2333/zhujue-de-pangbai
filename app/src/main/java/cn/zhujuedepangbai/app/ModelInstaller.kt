package cn.zhujuedepangbai.app

import android.content.Context
import java.io.File

/**
 * 把打包在 assets 里的离线模型装进应用私有目录。
 * 老用户已有模型时按字节数跳过；首次安装或清除数据后从 assets 复制。
 */
object ModelInstaller {
    private data class Model(val asset: String, val target: String, val bytes: Long)

    private val models = listOf(
        Model("models/speaker.onnx", "speaker/speaker.onnx", 39_593_762L),
        Model("models/asr/encoder-epoch-99-avg-1.int8.onnx", "asr/encoder-epoch-99-avg-1.int8.onnx", 15_366_685L),
        Model("models/asr/decoder-epoch-99-avg-1.onnx", "asr/decoder-epoch-99-avg-1.onnx", 7_509_745L),
        Model("models/asr/joiner-epoch-99-avg-1.int8.onnx", "asr/joiner-epoch-99-avg-1.int8.onnx", 1_795_562L),
        Model("models/asr/tokens.txt", "asr/tokens.txt", 48_697L),
    )

    fun isReady(context: Context): Boolean = models.all { model ->
        val file = file(context, model)
        file.isFile && file.length() == model.bytes
    }

    fun ensure(context: Context): Result<Unit> = runCatching {
        models.forEach { model ->
            val target = file(context, model)
            if (target.isFile && target.length() == model.bytes) return@forEach
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.part")
            context.assets.open(model.asset).use { input ->
                temp.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
            }
            check(temp.length() == model.bytes) { "模型大小不匹配：${model.asset}" }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    private fun file(context: Context, model: Model) = File(context.filesDir, model.target)
}
