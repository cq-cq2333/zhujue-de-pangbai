package cn.zhujuedepangbai.app

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** 主角声纹只存应用私有空间，可删除；不随素材外发。 */
class SpeakerProfile(context: Context) {
    private val file = File(context.filesDir, "speaker/profile.f32")

    fun exists(): Boolean = file.isFile && file.length() > 0

    fun load(): FloatArray? = try {
        if (!exists()) null
        DataInputStream(file.inputStream().buffered()).use { input ->
            val count = input.readInt()
            if (count <= 0 || count > 100_000) return null
            FloatArray(count) { input.readFloat() }
        }
    } catch (_: Exception) {
        null
    }

    fun save(embedding: FloatArray) {
        file.parentFile?.mkdirs()
        DataOutputStream(file.outputStream().buffered()).use { output ->
            output.writeInt(embedding.size)
            embedding.forEach(output::writeFloat)
        }
    }

    fun clear() {
        file.delete()
    }
}
