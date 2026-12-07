package cn.zhujuedepangbai.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import cn.zhujuedepangbai.app.inference.ApiConfig
import cn.zhujuedepangbai.app.inference.ApiGeneration
import cn.zhujuedepangbai.app.inference.GenerationKind
import cn.zhujuedepangbai.app.inference.Source
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 本地章节队列：pending/failed 章节留在 SQLite，配置齐全且联网时逐条执行云端生成。
 * 生成完整后才写 done，首页只读 done；失败保留任务，等下次 kick（启动、录音、网络恢复）重试。
 */
object ChapterQueue {
    private var appContext: Context? = null
    private var store: RecordingStore? = null
    private var settings: ApiSettings? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)

    fun configure(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val recordingStore = RecordingStore(app)
        store = recordingStore
        settings = ApiSettings(app)
        // 上次进程可能死在生成中途：先把遗留的 running 复位，再开始处理。
        recordingStore.resetInterruptedChapters(System.currentTimeMillis())
        val manager = app.getSystemService(ConnectivityManager::class.java)
        runCatching {
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    kick()
                }
            })
        }
        kick()
    }

    fun kick() {
        val context = appContext ?: return
        if (!running.compareAndSet(false, true)) return
        scope.launch {
            try {
                // 一次 kick 排空 pending 队列；本轮试过的任务不再重取，失败的留给下一轮。
                val attempted = HashSet<Long>()
                while (processOne(context, attempted)) {
                    // 继续处理下一条。
                }
            } catch (_: Exception) {
                // 单条失败不影响后续；任务状态已写回 failed，等待下次 kick。
            } finally {
                running.set(false)
            }
        }
    }

    private fun processOne(context: Context, attempted: MutableSet<Long>): Boolean {
        val store = store ?: return false
        val settings = settings ?: return false
        if (!settings.isConfigured()) return false
        if (!hasInternet(context)) return false
        val job = store.nextPendingChapter(attempted) ?: return false
        attempted += job.id
        val entries = store.eventEntries(job.eventId)
        if (entries.isEmpty()) {
            store.markChapterFailed(job.id, "没有可用素材。", System.currentTimeMillis())
            return true
        }
        store.markChapterRunning(job.id, System.currentTimeMillis())
        val sources = entries.map { Source("e-${it.id}", it.text) }
        val styleSettings = StyleSettings(context)
        val style = job.presetId?.let { StylePresets.byId(it) } ?: styleSettings.defaultPreset()
        val continuity = buildString {
            if (styleSettings.protagonist().isNotBlank()) {
                append("主角化名：${styleSettings.protagonist()}。")
            }
            append("人称：${styleSettings.person()}。")
        }
        try {
            val output = ApiGeneration(
                ApiConfig(settings.baseUrl(), settings.apiKey() ?: "", settings.model()),
            ).generate(GenerationKind.CHAPTER, sources, "", {}, style.prompt + continuity)
            // 在途期间素材被删：结果丢弃，不写入 done。
            if (store.entriesByIds(job.sources).size != job.sources.size) {
                store.markChapterFailed(job.id, "素材已删除，结果已丢弃。", System.currentTimeMillis())
                return true
            }
            store.markChapterDone(
                job.id,
                output.fields["title"].orEmpty().trim().ifBlank { "未命名" },
                output.fields["excerpt"].orEmpty().trim(),
                Paragraphs.paragraphize(output.fields["body"].orEmpty().trim()),
                style.id,
                System.currentTimeMillis(),
            )
        } catch (error: Exception) {
            store.markChapterFailed(job.id, error.message ?: "生成失败。", System.currentTimeMillis())
        }
        return true
    }

    private fun hasInternet(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
