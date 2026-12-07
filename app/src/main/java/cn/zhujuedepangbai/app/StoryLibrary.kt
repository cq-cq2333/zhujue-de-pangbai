package cn.zhujuedepangbai.app

import android.content.Context
import java.io.IOException
import java.time.format.DateTimeParseException
import org.json.JSONException

/**
 * 阅读数据源。S3 阶段从 debug 的 assets/library.json 读取合成素材，且只在显式带
 * fixtures 启动参数时加载；正式入口与设备测试默认空库。
 * 真实本地数据库在 S4/S5 接入，届时替换此实现。
 */
class StoryLibrary(private val context: Context) {
    fun load(): List<Story> = try {
        context.assets.open(ASSET).use { input ->
            StoryParser.parse(String(input.readBytes(), Charsets.UTF_8))
        }
    } catch (_: IOException) {
        emptyList()
    } catch (_: JSONException) {
        emptyList()
    } catch (_: DateTimeParseException) {
        emptyList()
    }

    private companion object {
        const val ASSET = "library.json"
    }
}
