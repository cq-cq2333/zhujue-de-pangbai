package cn.zhujuedepangbai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.window.Dialog
import cn.zhujuedepangbai.app.inference.ApiConfig
import cn.zhujuedepangbai.app.inference.ApiGeneration
import cn.zhujuedepangbai.app.inference.GenerationKind
import cn.zhujuedepangbai.app.inference.Source
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 素材问答：按日期（可选）检索素材，回答带出处，可点回原文。 */
class AskActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AskScreen() }
    }
}

@Composable
private fun AskScreen() {
    val context = LocalContext.current
    val store = remember { RecordingStore(context) }
    val settings = remember { ApiSettings(context) }
    val scope = rememberCoroutineScope()
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val paper = colorResource(R.color.paper)
    val rule = colorResource(R.color.rule)

    var dateText by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var cited by remember { mutableStateOf(emptyList<RecordingEntry>()) }
    var detail by remember { mutableStateOf<RecordingEntry?>(null) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var call by remember { mutableStateOf<ApiGeneration?>(null) }

    fun startAsk() {
        if (question.isBlank()) {
            status = context.getString(R.string.ask_need_question)
            return
        }
        if (!settings.isConfigured()) {
            status = context.getString(R.string.ask_not_configured)
            return
        }
        val date = dateText.trim().takeIf { it.isNotEmpty() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val entries = if (date != null) {
            val zone = ZoneId.systemDefault()
            store.entriesBetween(
                date.atStartOfDay(zone).toInstant().toEpochMilli(),
                date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        } else {
            store.recentEntries(20).reversed()
        }
        if (entries.isEmpty()) {
            status = context.getString(R.string.ask_no_sources)
            return
        }
        busy = true
        status = context.getString(R.string.ask_working)
        answer = ""
        cited = emptyList()
        val generation = ApiGeneration(
            ApiConfig(settings.baseUrl(), settings.apiKey() ?: "", settings.model()),
        )
        call = generation
        job = scope.launch {
            try {
                val output = withContext(Dispatchers.IO) {
                    generation.generate(
                        GenerationKind.ANSWER,
                        entries.map { Source("e-${it.id}", it.text) },
                        question.trim(),
                        {},
                    )
                }
                val text = output.fields["answer"].orEmpty().trim()
                val ids = output.sourceIds.mapNotNull { it.removePrefix("e-").toLongOrNull() }
                val stillThere = store.entriesByIds(ids)
                if (stillThere.size != ids.size) {
                    // 在途请求返回前素材被删：结果丢弃，不展示也不落库。
                    answer = ""
                    cited = emptyList()
                    status = context.getString(R.string.ask_discarded)
                } else {
                    answer = text
                    cited = stillThere
                    store.saveAnswer(question.trim(), text, ids, System.currentTimeMillis())
                    status = context.getString(R.string.ask_done)
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                status = context.getString(R.string.ask_cancelled)
            } catch (error: Exception) {
                status = error.message ?: context.getString(R.string.ask_failed)
            } finally {
                busy = false
                call = null
                job = null
            }
        }
    }

    fun cancelAsk() {
        call?.cancel()
        job?.cancel()
        busy = false
        status = context.getString(R.string.ask_cancelled)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            BasicText(
                text = stringResource(R.string.ask_title),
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
            FieldLabel(stringResource(R.string.ask_date_hint))
            AskField(value = dateText, onValueChange = { dateText = it }, singleLine = true)
            Spacer(Modifier.height(12.dp))
            FieldLabel(stringResource(R.string.ask_question_hint))
            AskField(value = question, onValueChange = { question = it }, singleLine = false)
            Spacer(Modifier.height(14.dp))
            Row {
                AskButton(stringResource(R.string.ask_button), filled = true, enabled = !busy) { startAsk() }
                Spacer(Modifier.width(12.dp))
                AskButton(stringResource(R.string.ask_cancel), filled = false, enabled = busy) { cancelAsk() }
            }
            Spacer(Modifier.height(12.dp))
            BasicText(
                text = status,
                style = TextStyle(color = secondary, fontSize = 13.sp, lineHeight = 20.sp),
            )
            if (answer.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                BasicText(
                    text = stringResource(R.string.ask_answer),
                    style = TextStyle(color = secondary, fontSize = 13.sp, letterSpacing = 1.sp),
                )
                Spacer(Modifier.height(6.dp))
                BasicText(
                    text = answer,
                    style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 26.sp),
                )
            }
            if (cited.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                BasicText(
                    text = stringResource(R.string.ask_sources),
                    style = TextStyle(color = secondary, fontSize = 13.sp, letterSpacing = 1.sp),
                )
                cited.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { detail = entry }
                            .padding(vertical = 8.dp),
                    ) {
                        BasicText(
                            text = formatTime(entry.startAt),
                            style = TextStyle(color = secondary, fontSize = 12.sp),
                        )
                        BasicText(
                            text = entry.text,
                            style = TextStyle(color = ink, fontSize = 15.sp, lineHeight = 23.sp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(rule))
            Spacer(Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.ask_note),
                style = TextStyle(color = secondary, fontSize = 12.sp, lineHeight = 19.sp),
            )
        }
    }

    detail?.let { entry ->
        Dialog(onDismissRequest = { detail = null }) {
            Column(
                modifier = Modifier
                    .background(paper, RoundedCornerShape(12.dp))
                    .padding(20.dp),
            ) {
                BasicText(
                    text = formatTime(entry.startAt),
                    style = TextStyle(color = secondary, fontSize = 12.sp),
                )
                Spacer(Modifier.height(8.dp))
                BasicText(
                    text = entry.text,
                    style = TextStyle(color = ink, fontSize = 15.sp, lineHeight = 24.sp),
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    BasicText(
        text = text,
        modifier = Modifier.padding(bottom = 6.dp),
        style = TextStyle(color = colorResource(R.color.secondary_ink), fontSize = 13.sp),
    )
}

@Composable
private fun AskField(value: String, onValueChange: (String) -> Unit, singleLine: Boolean) {
    val ink = colorResource(R.color.ink)
    val rule = colorResource(R.color.rule)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, rule, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            textStyle = TextStyle(color = ink, fontSize = 15.sp, lineHeight = 24.sp),
            cursorBrush = SolidColor(ink),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AskButton(text: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val ink = colorResource(R.color.ink)
    val paper = colorResource(R.color.paper)
    val rule = colorResource(R.color.rule)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .height(44.dp)
            .widthIn(min = 110.dp)
            .then(
                if (filled) Modifier.background(if (enabled) ink else rule, shape)
                else Modifier.border(1.dp, if (enabled) ink else rule, shape),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = if (filled) paper else ink, fontSize = 15.sp),
        )
    }
}

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm:ss"))
