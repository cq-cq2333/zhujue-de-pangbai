package cn.zhujuedepangbai.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.zhujuedepangbai.app.ui.NarratorColors
import cn.zhujuedepangbai.app.ui.NarratorType
import cn.zhujuedepangbai.app.ui.ProvideNarratorTheme
import cn.zhujuedepangbai.app.ui.palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 章节详情：A2 的阅读页，改写入口收在「更多」里。 */
class ChapterDetailActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_BODY = "body"
        private const val EXTRA_DATE_LABEL = "date_label"
        private const val EXTRA_STYLE = "style"
        private const val EXTRA_STYLE_ID = "style_id"
        private const val EXTRA_SOURCES = "sources"
        private const val EXTRA_CHAPTER_ID = "chapter_id"
        private const val EXTRA_EVENT_ID = "event_id"
        private const val EXTRA_PROGRESS_KEY = "progress_key"
        private const val EXTRA_SOURCE_IDS = "source_ids"

        fun intent(context: Context, story: Story): Intent = Intent(context, ChapterDetailActivity::class.java)
            .putExtra(EXTRA_TITLE, story.title)
            .putExtra(EXTRA_BODY, story.body)
            .putExtra(EXTRA_DATE_LABEL, story.eventDateLabel)
            .putExtra(EXTRA_STYLE, story.styleName)
            .putExtra(EXTRA_STYLE_ID, story.styleId)
            .putExtra(EXTRA_SOURCES, story.sources.size)
            .putExtra(EXTRA_CHAPTER_ID, story.chapterId)
            .putExtra(EXTRA_EVENT_ID, story.eventId)
            .putExtra(EXTRA_PROGRESS_KEY, story.progressKey)
            .putExtra(
                EXTRA_SOURCE_IDS,
                story.sources.mapNotNull { it.removePrefix("e-").toLongOrNull() }.toLongArray(),
            )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val styleSettings = StyleSettings(this)
        val theme = styleSettings.defaultPreset().theme
        val night = styleSettings.night()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !theme.palette(night).dark
            isAppearanceLightNavigationBars = !theme.palette(night).dark
        }
        setContent {
            ProvideNarratorTheme(theme, night) {
                DetailScreen(
                    title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                    body = intent.getStringExtra(EXTRA_BODY).orEmpty(),
                    dateLabel = intent.getStringExtra(EXTRA_DATE_LABEL).orEmpty(),
                    styleName = intent.getStringExtra(EXTRA_STYLE).orEmpty(),
                    sources = intent.getIntExtra(EXTRA_SOURCES, 0),
                    chapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, 0L),
                    eventId = intent.getLongExtra(EXTRA_EVENT_ID, 0L),
                    progressKey = intent.getLongExtra(EXTRA_PROGRESS_KEY, 0L),
                    sourceIds = intent.getLongArrayExtra(EXTRA_SOURCE_IDS)?.toList() ?: emptyList(),
                    onBack = { finish() },
                )
            }
        }
    }
}

@Composable
private fun DetailScreen(
    title: String,
    body: String,
    dateLabel: String,
    styleName: String,
    sources: Int,
    chapterId: Long,
    eventId: Long,
    progressKey: Long,
    sourceIds: List<Long>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { RecordingStore(context) }
    val ink = NarratorColors.current.ink
    val secondary = NarratorColors.current.secondary
    val muted = NarratorColors.current.muted
    val paper = NarratorColors.current.paper
    val accent = NarratorColors.current.accent
    val indigo = NarratorColors.current.indigo
    val indigoSoft = NarratorColors.current.indigoSoft
    var moreOpen by remember { mutableStateOf(false) }
    var presetsOpen by remember { mutableStateOf(false) }
    var sourcesOpen by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val sourceEntries = remember(sourceIds) { store.entriesByIds(sourceIds) }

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
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onBack)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        colorFilter = ColorFilter.tint(secondary),
                    )
                    Spacer(Modifier.size(6.dp))
                    BasicText(
                        text = stringResource(R.string.detail_back),
                        style = NarratorType.meta.copy(color = secondary, letterSpacing = 2.sp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.clickable { moreOpen = true }.padding(8.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_more),
                        contentDescription = stringResource(R.string.detail_more),
                        modifier = Modifier.size(20.dp),
                        colorFilter = ColorFilter.tint(secondary),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .size(width = 40.dp, height = 3.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(14.dp))
            if (dateLabel.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        colorFilter = ColorFilter.tint(muted),
                    )
                    Spacer(Modifier.size(8.dp))
                    BasicText(
                        text = dateLabel,
                        style = NarratorType.meta.copy(color = muted, letterSpacing = 2.sp),
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
            BasicText(
                text = title,
                style = NarratorType.display.copy(color = ink, letterSpacing = 2.sp),
            )
            if (styleName.isNotEmpty() || sources > 0) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_book),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        colorFilter = ColorFilter.tint(indigo),
                    )
                    Spacer(Modifier.size(8.dp))
                    BasicText(
                        text = if (sources > 0) "取材自 $sources 条记录" else "",
                        modifier = if (sourceEntries.isNotEmpty()) {
                            Modifier.clickable { sourcesOpen = true }
                        } else {
                            Modifier
                        },
                        style = NarratorType.meta.copy(color = indigo, letterSpacing = 1.sp),
                    )
                    if (styleName.isNotEmpty()) {
                        Spacer(Modifier.size(10.dp))
                        BasicText(
                            text = "· $styleName",
                            style = NarratorType.meta.copy(color = muted, letterSpacing = 1.sp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            BasicText(
                text = body,
                style = NarratorType.body.copy(
                    color = ink,
                    textIndent = TextIndent(firstLine = 2.em),
                ),
            )
            if (status.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                BasicText(
                    text = status,
                    style = NarratorType.meta.copy(color = secondary),
                )
            }
            if (sourceEntries.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                Row(
                    modifier = Modifier
                        .background(indigoSoft, RoundedCornerShape(12.dp))
                        .clickable { sourcesOpen = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_book),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        colorFilter = ColorFilter.tint(indigo),
                    )
                    Spacer(Modifier.size(8.dp))
                    BasicText(
                        text = "点开核对 ${sourceEntries.size} 条原始记录",
                        style = NarratorType.meta.copy(color = indigo, letterSpacing = 1.sp),
                    )
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (moreOpen) {
        Dialog(onDismissRequest = { moreOpen = false }) {
            Column(
                modifier = Modifier
                    .background(paper, RoundedCornerShape(14.dp))
                    .padding(20.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.detail_more),
                    style = NarratorType.title.copy(color = ink),
                )
                Spacer(Modifier.height(12.dp))
                BasicText(
                    text = stringResource(
                        if (chapterId > 0) R.string.detail_rewrite else R.string.detail_rewrite_unavailable,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = chapterId > 0) {
                            moreOpen = false
                            presetsOpen = true
                        }
                        .padding(vertical = 12.dp),
                    style = NarratorType.button.copy(
                        color = if (chapterId > 0) ink else muted,
                    ),
                )
            }
        }
    }

    if (presetsOpen) {
        Dialog(onDismissRequest = { presetsOpen = false }) {
            Column(
                modifier = Modifier
                    .background(paper, RoundedCornerShape(14.dp))
                    .padding(20.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.detail_rewrite),
                    style = NarratorType.title.copy(color = ink),
                )
                Spacer(Modifier.height(10.dp))
                StylePresets.all.forEach { preset ->
                    BasicText(
                        text = "${preset.name} · ${preset.genre}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                presetsOpen = false
                                val queued = store.enqueueChapterVersion(
                                    eventId,
                                    progressKey,
                                    preset.id,
                                    System.currentTimeMillis(),
                                )
                                ChapterQueue.kick()
                                status = context.getString(
                                    if (queued) R.string.detail_rewrite_queued else R.string.detail_rewrite_unavailable,
                                )
                            }
                            .padding(vertical = 12.dp),
                        style = NarratorType.button.copy(color = ink),
                    )
                }
            }
        }
    }

    if (sourcesOpen) {
        Dialog(onDismissRequest = { sourcesOpen = false }) {
            Column(
                modifier = Modifier
                    .background(paper, RoundedCornerShape(14.dp))
                    .padding(20.dp)
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                BasicText(
                    text = "取材自",
                    style = NarratorType.title.copy(color = ink),
                )
                Spacer(Modifier.height(12.dp))
                sourceEntries.forEach { entry ->
                    BasicText(
                        text = formatTime(entry.startAt) + " · " + when (entry.kind) {
                            "note" -> "手记"
                            else -> "转写"
                        },
                        style = NarratorType.meta.copy(color = muted, letterSpacing = 1.sp),
                    )
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        text = entry.text,
                        style = NarratorType.body.copy(color = ink),
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(NarratorColors.current.rule))
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))





