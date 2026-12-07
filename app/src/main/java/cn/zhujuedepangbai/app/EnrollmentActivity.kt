package cn.zhujuedepangbai.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import cn.zhujuedepangbai.app.asr.SpeakerEngine
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 首次使用绑定主角声纹：朗读约 10 秒，提取 embedding 后只存本机。 */
class EnrollmentActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { EnrollmentScreen(onBack = { finish() }) }
    }
}

@Composable
private fun EnrollmentScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val profile = remember { SpeakerProfile(context) }
    val scope = rememberCoroutineScope()
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val paper = colorResource(R.color.paper)
    var bound by remember { mutableStateOf(profile.exists()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun begin() {
        if (busy) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            status = context.getString(R.string.speaker_bind_need_permission)
            return
        }
        busy = true
        status = context.getString(R.string.speaker_bind_working)
        scope.launch {
            val result = withContext(Dispatchers.IO) { captureEmbedding(context) }
            busy = false
            result
                .onSuccess { embedding ->
                    profile.save(embedding)
                    bound = true
                    status = context.getString(R.string.speaker_bind_done)
                }
                .onFailure { error ->
                    status = error.message ?: context.getString(R.string.speaker_bind_failed)
                }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) begin() else status = context.getString(R.string.speaker_bind_need_permission)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(paper)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            BasicText(
                text = stringResource(R.string.speaker_back),
                modifier = Modifier
                    .clickable(onClick = onBack)
                    .padding(vertical = 6.dp),
                style = TextStyle(color = secondary, fontSize = 14.sp),
            )
            Spacer(Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.speaker_bind_title),
                modifier = Modifier.semantics { heading() },
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                ),
            )
            Spacer(Modifier.height(16.dp))
            BasicText(
                text = stringResource(R.string.speaker_bind_prompt),
                style = TextStyle(color = secondary, fontSize = 14.sp, lineHeight = 22.sp),
            )
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = stringResource(R.string.speaker_bind_sentence),
                style = TextStyle(color = ink, fontSize = 17.sp, lineHeight = 28.sp),
            )
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                EnrollButton(
                    text = stringResource(R.string.speaker_bind_start),
                    enabled = !busy,
                    onClick = {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            begin()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
                Spacer(Modifier.height(0.dp))
                if (bound) {
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    BasicText(
                        text = stringResource(R.string.speaker_bind_delete),
                        modifier = Modifier
                            .clickable {
                                profile.clear()
                                val store = RecordingStore(context)
                                try {
                                    store.clearSpeakerLabels()
                                } finally {
                                    store.close()
                                }
                                bound = false
                                status = context.getString(R.string.speaker_bind_deleted)
                            }
                            .padding(8.dp),
                        style = TextStyle(color = secondary, fontSize = 14.sp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            BasicText(
                text = if (bound) stringResource(R.string.speaker_bound) else stringResource(R.string.speaker_unbound),
                style = TextStyle(color = ink, fontSize = 14.sp),
            )
            if (status.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                BasicText(
                    text = status,
                    style = TextStyle(color = secondary, fontSize = 13.sp, lineHeight = 20.sp),
                )
            }
            Spacer(Modifier.height(20.dp))
            BasicText(
                text = stringResource(R.string.speaker_bind_note),
                style = TextStyle(color = secondary, fontSize = 12.sp, lineHeight = 19.sp),
            )
        }
    }
}

private fun captureEmbedding(context: Context): Result<FloatArray> {
    val model = File(context.filesDir, "speaker/speaker.onnx")
    if (!model.isFile) {
        return Result.failure(IllegalStateException(context.getString(R.string.speaker_bind_missing_model)))
    }
    val sampleRate = 16_000
    val min = AudioRecord.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
    )
    if (min <= 0) return Result.failure(IllegalStateException("无法初始化麦克风"))
    val recorder = AudioRecord.Builder()
        .setAudioFormat(
            AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build(),
        )
        .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        .setBufferSizeInBytes(maxOf(min, 16_000 * 2))
        .build()
    return try {
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            return Result.failure(IllegalStateException("无法打开麦克风"))
        }
        recorder.startRecording()
        val target = sampleRate * 10
        val samples = FloatArray(target)
        val buffer = ShortArray(1_600)
        var read = 0
        while (read < target) {
            val count = recorder.read(buffer, 0, buffer.size)
            if (count <= 0) break
            for (i in 0 until count) {
                if (read + i >= target) break
                samples[read + i] = buffer[i] / 32_768f
            }
            read += count
        }
        if (read < sampleRate * 3) {
            return Result.failure(IllegalStateException(context.getString(R.string.speaker_bind_failed)))
        }
        SpeakerEngine(model.absolutePath).use { engine ->
            val embedding = engine.embed(samples.copyOf(read))
            if (embedding == null || embedding.isEmpty()) {
                Result.failure(IllegalStateException(context.getString(R.string.speaker_bind_failed)))
            } else {
                Result.success(embedding)
            }
        }
    } catch (error: Exception) {
        Result.failure(error)
    } finally {
        runCatching { recorder.stop() }
        recorder.release()
    }
}

@Composable
private fun EnrollButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val ink = colorResource(R.color.ink)
    val paper = colorResource(R.color.paper)
    val rule = colorResource(R.color.rule)
    Box(
        modifier = Modifier
            .height(44.dp)
            .background(if (enabled) ink else rule, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text = text, style = TextStyle(color = paper, fontSize = 15.sp))
    }
}
