package cn.zhujuedepangbai.app.capture

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import cn.zhujuedepangbai.app.R
import cn.zhujuedepangbai.app.RecordingPolicy
import cn.zhujuedepangbai.app.RecordingStore
import cn.zhujuedepangbai.app.SpeakerLabeler
import cn.zhujuedepangbai.app.SpeakerProfile
import cn.zhujuedepangbai.app.asr.RecognitionUpdate
import cn.zhujuedepangbai.app.asr.SpeakerEngine
import cn.zhujuedepangbai.app.asr.StreamingChineseRecognizer
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CaptureState(
    val active: Boolean = false,
    val status: String = "尚未开始记录",
    val partial: String = "",
    val finals: List<String> = emptyList(),
    val firstPartialMs: Long? = null,
    val backlogMs: Long = 0,
    val peakBacklogMs: Long = 0,
    val durationMs: Long = 0,
)

class CaptureService : Service() {
    companion object {
        const val STOP = "cn.zhujuedepangbai.app.capture.STOP"
        private const val CHANNEL = "capture"
        private const val NOTIFICATION_ID = 1
        private const val RATE = 16_000
        private const val FRAME_SAMPLES = RATE / 10
        private val mutableState = MutableStateFlow(CaptureState())
        val state: StateFlow<CaptureState> = mutableState.asStateFlow()

        private fun milliseconds(samples: Long) = samples * 1000 / RATE

        /** 原音以 16-bit 小端 PCM 写入；保留与否由用户设置决定。 */
        private fun pcm16Bytes(samples: ShortArray, count: Int): ByteArray {
            val bytes = ByteArray(count * 2)
            for (index in 0 until count) {
                val value = samples[index].toInt()
                bytes[index * 2] = (value and 0xFF).toByte()
                bytes[index * 2 + 1] = ((value shr 8) and 0xFF).toByte()
            }
            return bytes
        }
    }

    private class Session {
        val frames = ArrayBlockingQueue<FloatArray>(100)
        val stopped = AtomicBoolean(false)
        val readerDone = AtomicBoolean(false)
        val recorded = AtomicLong(0)
        val decoded = AtomicLong(0)
        val startedAt = AtomicLong(0)
        val error = AtomicReference<String?>(null)
        var keepAudio = false
        var audio: OutputStream? = null
        var audioPath: String? = null
        private val utterance = ArrayList<Short>()

        /** 当前句的 PCM，定稿后取走做声纹判定；上限 30 秒防止长句无限增长。 */
        fun appendAudio(samples: ShortArray, count: Int) = synchronized(utterance) {
            for (index in 0 until count) utterance.add(samples[index])
            val overflow = utterance.size - RATE * 30
            if (overflow > 0) utterance.subList(0, overflow).clear()
        }

        fun takeAudio(): FloatArray = synchronized(utterance) {
            val samples = FloatArray(utterance.size) { utterance[it] / 32_768f }
            utterance.clear()
            samples
        }

        fun interrupt(reason: String) {
            error.compareAndSet(null, reason)
            stopped.set(true)
        }
    }

    private var current: Session? = null
    private var store: RecordingStore? = null
    private var sessionId: Long? = null
    private var lastFinalAt = 0L
    private var speakerEngine: SpeakerEngine? = null
    private var speakerLabeler: SpeakerLabeler? = null
    private val mainHandler by lazy { android.os.Handler(mainLooper) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = RecordingStore(applicationContext)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "录音状态", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            val session = current
            if (session == null) {
                stopSelf()
            } else {
                session.stopped.set(true)
                mutableState.update { it.copy(status = "正在暂停并定稿") }
            }
            return START_NOT_STICKY
        }
        if (current != null) return START_NOT_STICKY
        try {
            startForeground(NOTIFICATION_ID, recordingNotification())
        } catch (_: SecurityException) {
            mutableState.value = CaptureState(status = "无法启动麦克风，请在应用前台授予录音权限后重试")
            stopSelf()
            return START_NOT_STICKY
        }
        val session = Session()
        current = session
        if (RecordingPolicy.storageLow(filesDir.usableSpace)) {
            mutableState.value = CaptureState(status = "存储空间不足，无法开始记录")
            current = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        session.keepAudio = getSharedPreferences("recording_settings", MODE_PRIVATE)
            .getBoolean(RecordingPolicy.KEEP_AUDIO_PREF, false)
        val now = System.currentTimeMillis()
        sessionId = store?.startSession(now)
        lastFinalAt = now
        speakerLabeler = runCatching { SpeakerProfile(this).load() }.getOrNull()?.let(::SpeakerLabeler)
        mutableState.value = CaptureState(active = true, status = "正在加载语音模型")
        thread(name = "capture-asr") { recognize(session) }
        return START_NOT_STICKY
    }

    private fun recordingNotification(): Notification {
        val pause = PendingIntent.getService(
            this, 0, Intent(this, CaptureService::class.java).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.recording_notification_text))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.recording_pause), pause).build())
            .build()
    }

    private fun recognize(session: Session) {
        var recognizer: StreamingChineseRecognizer? = null
        var reader: Thread? = null
        try {
            recognizer = StreamingChineseRecognizer(File(filesDir, "asr"))
            if (!session.stopped.get()) {
                reader = thread(name = "capture-microphone") { readMicrophone(session) }
                while (!session.readerDone.get() || session.frames.isNotEmpty()) {
                    val frame = session.frames.poll(100, TimeUnit.MILLISECONDS) ?: continue
                    val update = recognizer.accept(frame)
                    session.decoded.addAndGet(frame.size.toLong())
                    publish(session, update)
                }
                if (session.decoded.get() > 0) publish(session, recognizer.finish())
            }
        } catch (_: Exception) {
            session.interrupt("语音识别中断，请检查模型后重试")
        } catch (_: LinkageError) {
            session.interrupt("语音引擎未就绪，请检查安装包后重试")
        } finally {
            session.stopped.set(true)
            reader?.join()
            try {
                recognizer?.close()
            } catch (_: RuntimeException) {
                session.interrupt("语音引擎已中断，可重新开始")
            } finally {
                mainHandler.post {
                    if (current === session) {
                        current = null
                        val activeSession = sessionId
                        if (activeSession != null) {
                            runCatching { store?.endSession(activeSession, System.currentTimeMillis()) }
                        }
                        sessionId = null
                        mutableState.update {
                            it.copy(active = false, partial = "", status = session.error.get() ?: "已暂停")
                        }
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun publish(session: Session, update: RecognitionUpdate) {
        val final = update.finalized?.takeIf { it.isNotBlank() }
        val activeSession = sessionId
        if (activeSession != null) {
            if (final == null) {
                if (update.partial.isNotBlank()) {
                    runCatching { store?.saveDraft(activeSession, update.partial, lastFinalAt) }
                }
            } else {
                val now = System.currentTimeMillis()
                val speaker = speakerFor(session.takeAudio())
                runCatching {
                    store?.deleteDraft(activeSession)
                    store?.attachNewTranscript(activeSession, final, lastFinalAt.coerceAtMost(now), now, speaker)
                    store?.enqueueChapterIfTurningPoint(final, now)
                }
                lastFinalAt = now
            }
        }
        mutableState.update { previous ->
            val first = previous.firstPartialMs ?: if (update.partial.isNotBlank()) {
                SystemClock.elapsedRealtime() - session.startedAt.get()
            } else null
            previous.copy(
                partial = update.partial,
                finals = if (final == null) previous.finals else previous.finals + final,
                firstPartialMs = first,
                backlogMs = milliseconds(session.recorded.get() - session.decoded.get()),
            )
        }
    }

    @SuppressLint("MissingPermission") // The visible activity requests RECORD_AUDIO before starting.
    private fun readMicrophone(session: Session) {
        var recorder: AudioRecord? = null
        try {
            val format = AudioFormat.Builder().setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
            val minimum = AudioRecord.getMinBufferSize(RATE, format.channelMask, format.encoding)
            check(minimum > 0)
            recorder = AudioRecord.Builder().setAudioFormat(format)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setBufferSizeInBytes(maxOf(minimum, FRAME_SAMPLES * 2 * 4)).build()
            check(recorder.state == AudioRecord.STATE_INITIALIZED)
            if (session.stopped.get()) return
            recorder.startRecording()
            check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            session.startedAt.set(SystemClock.elapsedRealtime())
            mutableState.update { it.copy(status = "正在录音和转写") }
            if (session.keepAudio) {
                val activeSession = sessionId
                if (activeSession != null) {
                    val dir = File(filesDir, "audio").apply { mkdirs() }
                    val file = File(dir, "session-$activeSession.pcm")
                    session.audio = FileOutputStream(file).buffered()
                    session.audioPath = file.absolutePath
                }
            }
            val buffer = ShortArray(FRAME_SAMPLES)
            var storageCheckCounter = 0
            while (!session.stopped.get()) {
                if (Build.VERSION.SDK_INT >= 29 && recorder.activeRecordingConfiguration?.isClientSilenced == true) {
                    session.interrupt("麦克风被系统静音，记录出现缺口，可重新开始")
                    break
                }
                val count = recorder.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (count < 0) {
                    session.interrupt("麦克风读取中断，记录出现缺口，可重新开始")
                    break
                }
                if (count == 0) continue
                val recorded = session.recorded.addAndGet(count.toLong())
                session.audio?.let { out -> out.write(pcm16Bytes(buffer, count)) }
                session.appendAudio(buffer, count)
                if (++storageCheckCounter >= 100) {
                    storageCheckCounter = 0
                    if (RecordingPolicy.storageLow(filesDir.usableSpace)) {
                        session.interrupt("存储空间不足，记录已停止")
                        break
                    }
                }
                val backlog = milliseconds(recorded - session.decoded.get())
                mutableState.update {
                    it.copy(
                        durationMs = milliseconds(recorded),
                        backlogMs = backlog,
                        peakBacklogMs = maxOf(it.peakBacklogMs, backlog),
                    )
                }
                if (!session.frames.offer(FloatArray(count) { buffer[it] / 32768f })) {
                    session.interrupt("转写积压超过缓冲容量，记录出现缺口，可重新开始")
                }
            }
        } catch (_: SecurityException) {
            session.interrupt("麦克风权限已撤销，授权后可重新开始")
        } catch (_: RuntimeException) {
            session.interrupt("麦克风不可用，检查占用情况后可重新开始")
        } finally {
            try {
                if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
            } catch (_: IllegalStateException) {
                session.interrupt("麦克风已中断，可重新开始")
            } finally {
                try {
                    session.audio?.close()
                } catch (_: Exception) {
                    // 原音写入失败不影响转写结果。
                }
                val audioPath = session.audioPath
                val activeSession = sessionId
                if (audioPath != null && activeSession != null) {
                    runCatching { store?.setAudioPath(activeSession, audioPath) }
                }
                recorder?.release()
                session.readerDone.set(true)
            }
        }
    }

    /** 有主角声纹与模型时按句判定；失败或未绑定时返回 null（未标注）。 */
    private fun speakerFor(samples: FloatArray): String? {
        if (samples.size < RATE / 2) return null
        val labeler = speakerLabeler ?: return null
        val engine = speakerEngine ?: runCatching {
            val model = File(filesDir, "speaker/speaker.onnx")
            if (!model.isFile) null else SpeakerEngine(model.absolutePath)
        }.getOrNull()?.also { speakerEngine = it } ?: return null
        return runCatching {
            engine.embed(samples)?.let(labeler::label)
        }.getOrNull()
    }

    override fun onDestroy() {
        current?.interrupt("录音服务已中断，记录出现缺口，可重新开始")
        speakerEngine?.close()
        speakerEngine = null
        speakerLabeler = null
        val activeSession = sessionId
        if (activeSession != null) {
            runCatching { store?.endSession(activeSession, System.currentTimeMillis()) }
        }
        sessionId = null
        super.onDestroy()
    }
}
