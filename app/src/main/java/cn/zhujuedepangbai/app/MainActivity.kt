package cn.zhujuedepangbai.app

import android.app.DatePickerDialog
import android.content.Intent
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.zhujuedepangbai.app.ui.AppTheme
import cn.zhujuedepangbai.app.ui.NarratorColors
import cn.zhujuedepangbai.app.ui.NodeStyle
import cn.zhujuedepangbai.app.ui.palette
import cn.zhujuedepangbai.app.ui.NarratorType
import cn.zhujuedepangbai.app.ui.ProvideNarratorTheme
import java.time.OffsetDateTime
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var appliedTheme: AppTheme? = null
    private var appliedNight: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ChapterQueue.configure(applicationContext)
        val styleSettings = StyleSettings(this)
        val theme = styleSettings.defaultPreset().theme
        val night = styleSettings.night()
        appliedTheme = theme
        appliedNight = night
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !theme.palette(night).dark
            isAppearanceLightNavigationBars = !theme.palette(night).dark
        }
        val fixtures = intent.getBooleanExtra("fixtures", false)
        if (!fixtures) {
            val chapters = ChapterLibrary(this).load()
            val archived = getSharedPreferences(OnboardingActivity.PREFS, MODE_PRIVATE)
                .getBoolean(OnboardingActivity.KEY_DONE, false)
            if (chapters.isEmpty() && !archived) {
                startActivity(Intent(this, OnboardingActivity::class.java))
                finish()
                return
            }
            if (chapters.isNotEmpty() && !archived) {
                getSharedPreferences(OnboardingActivity.PREFS, MODE_PRIVATE)
                    .edit().putBoolean(OnboardingActivity.KEY_DONE, true).apply()
            }
            setContent { ProvideNarratorTheme(theme, night) { NarratorApp(chapters) } }
            return
        }
        setContent { ProvideNarratorTheme(theme, night) { NarratorApp(StoryLibrary(this).load()) } }
    }

    override fun onResume() {
        super.onResume()
        val settings = StyleSettings(this)
        val themeChanged = appliedTheme != null && appliedTheme != settings.defaultPreset().theme
        val nightChanged = appliedNight != null && appliedNight != settings.night()
        if (themeChanged || nightChanged) {
            recreate()
        }
    }
}

private sealed interface TimelineItem {
    val key: String

    data class Month(val label: String, override val key: String) : TimelineItem
    data class Chapter(val story: Story, val index: Int) : TimelineItem {
        override val key: String = "chapter-${story.id}"
    }
}

private fun buildTimeline(stories: List<Story>): List<TimelineItem> {
    val items = ArrayList<TimelineItem>()
    var lastMonth: YearMonth? = null
    stories.forEachIndexed { index, story ->
        val month = YearMonth.from(story.eventStart)
        if (month != lastMonth) {
            items += TimelineItem.Month(TimelineCopy.monthLabel(story.eventStart), "month-$month")
            lastMonth = month
        }
        items += TimelineItem.Chapter(story, index)
    }
    return items
}

@Composable
private fun NarratorApp(stories: List<Story>) {
    val paper = NarratorColors.current.paper
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(paper),
    ) {
        if (stories.isEmpty()) EmptyLibrary() else TimelineLibrary(stories)
    }
}

@Composable
private fun AnimatedTitle(modifier: Modifier = Modifier) {
    var entered by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (entered) 1f else 0f, tween(700), label = "titleAlpha")
    val scale by animateFloatAsState(if (entered) 1f else 0.92f, tween(700), label = "titleScale")
    LaunchedEffect(Unit) { entered = true }
    BasicText(
        text = stringResource(R.string.app_name),
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            scaleX = scale
            scaleY = scale
        },
        style = NarratorType.display.copy(
            color = NarratorColors.current.ink,
            fontFamily = FontFamily.Serif,
            letterSpacing = 6.sp,
        ),
    )
}

@Composable
private fun EmptyLibrary() {
    val context = LocalContext.current
    val ink = NarratorColors.current.ink
    val secondary = NarratorColors.current.secondary
    val accent = NarratorColors.current.accent
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(36.dp))
        AnimatedTitle()
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .width(36.dp)
                .height(3.dp)
                .background(accent, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.height(18.dp))
        BasicText(
            text = stringResource(R.string.empty_title),
            style = NarratorType.title.copy(color = ink, fontSize = 18.sp, letterSpacing = 1.sp),
        )
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = stringResource(R.string.empty_description),
            style = NarratorType.excerpt.copy(color = secondary),
        )
        Spacer(Modifier.height(24.dp))
        EntryButton(stringResource(R.string.entry_start_recording), filled = true) {
            val first = RecordingGuide.consume(context)
            context.startActivity(
                Intent(context, RecordingActivity::class.java)
                    .putExtra(RecordingActivity.EXTRA_GUIDE_START, first),
            )
        }
        Spacer(Modifier.height(10.dp))
        EntryButton(stringResource(R.string.entry_write_note), filled = false) {
            context.startActivity(
                Intent(context, RecordingActivity::class.java)
                    .putExtra(RecordingActivity.EXTRA_OPEN_NOTE, true)
                    .putExtra(RecordingActivity.EXTRA_AUTO_START, false),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun TimelineLibrary(stories: List<Story>) {
    val context = LocalContext.current
    val paper = NarratorColors.current.paper
    val rule = NarratorColors.current.rule
    val live = remember(stories) {
        mutableStateOf(stories.sortedBy { it.eventStart.toInstant().toEpochMilli() })
    }
    val timeline = remember(live.value) { buildTimeline(live.value) }
    val store = remember { RecordingStore(context) }
    var inFlight by remember { mutableStateOf(store.inFlightChapterCount()) }
    var failed by remember { mutableStateOf(store.failedChapterCount()) }
    val listState = rememberLazyListState()
    val progress = remember { ReadingProgress(context) }
    var readIds by remember { mutableStateOf(progress.readIds()) }
    var barVisible by remember { mutableStateOf(true) }
    var recordGuide by remember { mutableStateOf(RecordingGuide.shouldShow(context)) }
    var initialScrollDone by remember { mutableStateOf(false) }
    val openRecording: () -> Unit = {
        val first = RecordingGuide.consume(context)
        recordGuide = false
        context.startActivity(
            Intent(context, RecordingActivity::class.java)
                .putExtra(RecordingActivity.EXTRA_GUIDE_START, first),
        )
    }
    val summary = remember(live.value) {
        TimelineCopy.summary(live.value.size, live.value.maxByOrNull { it.eventEnd }?.eventEnd)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1500)
            val nextInFlight = store.inFlightChapterCount()
            val nextFailed = store.failedChapterCount()
            if (inFlight > 0 && nextInFlight == 0) {
                live.value = ChapterLibrary(context).load()
                    .sortedBy { it.eventStart.toInstant().toEpochMilli() }
            }
            inFlight = nextInFlight
            failed = nextFailed
        }
    }
    LaunchedEffect(timeline) {
        if (initialScrollDone) return@LaunchedEffect
        val initial = ReadingSession.initialStory(live.value, progress.lastStoryId(), progress.readIds())
        val index = initial?.let { story -> timeline.indexOfFirst { it is TimelineItem.Chapter && it.story.id == story.id } } ?: -1
        if (index >= 0) listState.scrollToItem(index + 1)
        initialScrollDone = true
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            barVisible = !scrolling
        }
    }

    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }
    var pickerMonth by remember { mutableStateOf(YearMonth.now()) }
    var pickerDay by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var highlightedStory by remember { mutableStateOf<String?>(null) }

    val jumpToDay: (LocalDate) -> Unit = { selected ->
        val target = TimelineJump.targetIndex(live.value, selected)
        if (target >= 0) {
            val story = live.value[target]
            val lazyIndex = timeline.indexOfFirst {
                it is TimelineItem.Chapter && it.story.id == story.id
            }
            if (lazyIndex >= 0) {
                scope.launch { listState.scrollToItem(lazyIndex + 1) }
            }
            highlightedStory = story.id
            val exact = TimelineJump.contains(story, selected)
            Toast.makeText(
                context,
                if (exact) "已跳到「${story.title}」" else "那天没有章节，已跳到最近一篇",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LaunchedEffect(highlightedStory) {
        val id = highlightedStory ?: return@LaunchedEffect
        delay(2200)
        if (highlightedStory == id) highlightedStory = null
    }

    val openDatePicker: () -> Unit = {
        pickerMonth = YearMonth.now()
        pickerDay = LocalDate.now()
        showDatePicker = true
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 132.dp),
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedTitle()
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        text = summary,
                        style = NarratorType.meta.copy(
                            color = NarratorColors.current.muted,
                            letterSpacing = 2.sp,
                        ),
                    )
                }
            }
            items(timeline, key = { it.key }) { item ->
                when (item) {
                    is TimelineItem.Month -> MonthDivider(item.label, onClick = openDatePicker)
                    is TimelineItem.Chapter -> TimelineRow(
                        story = item.story,
                        index = item.index,
                        unread = item.story.unread && item.story.id !in readIds,
                        dateLabel = TimelineCopy.axisDate(item.story.eventStart, item.story.eventEnd),
                        leftSide = item.index % 2 == 0,
                        highlighted = highlightedStory == item.story.id,
                        onDateClick = openDatePicker,
                        onOpen = {
                            progress.markShown(item.story.id)
                            readIds = readIds + item.story.id
                            context.startActivity(ChapterDetailActivity.intent(context, item.story))
                        },
                    )
                }
            }
            if (failed > 0) {
                item(key = "failed") {
                    RetryRow(failed = failed) {
                        store.retryFailedChapters()
                        failed = 0
                        inFlight = store.inFlightChapterCount()
                        ChapterQueue.kick()
                    }
                }
            }
            item(key = "now") {
                NowMarker(active = inFlight > 0)
            }
        }

        if (recordGuide && barVisible) {
            RecordGuideHint(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 112.dp),
                onClick = openRecording,
            )
        }

        AnimatedVisibility(
            visible = barVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            BottomBar(
                onRecord = openRecording,
                onAsk = { context.startActivity(Intent(context, AskActivity::class.java)) },
                onSettings = { context.startActivity(Intent(context, SettingsActivity::class.java)) },
            )
        }
    }

    if (showDatePicker) {
        NarratorDatePickerDialog(
            month = pickerMonth,
            selected = pickerDay,
            onMonthChange = { pickerMonth = it },
            onSelect = { pickerDay = it },
            onConfirm = {
                showDatePicker = false
                jumpToDay(pickerDay ?: LocalDate.now())
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun MonthDivider(label: String, onClick: () -> Unit) {
    val rule = NarratorColors.current.rule
    val accent = NarratorColors.current.accent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(rule))
        BasicText(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp),
            style = NarratorType.meta.copy(color = accent, letterSpacing = 4.sp),
        )
        Box(Modifier.weight(1f).height(1.dp).background(rule))
    }
}

@Composable
private fun NarratorDatePickerDialog(
    month: YearMonth,
    selected: LocalDate?,
    onMonthChange: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = NarratorColors.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.paper, RoundedCornerShape(18.dp))
                .padding(20.dp),
        ) {
            BasicText(
                text = "跳到某一天",
                style = NarratorType.label.copy(color = palette.accent, letterSpacing = 3.sp),
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = "‹",
                    modifier = Modifier
                        .clickable { onMonthChange(month.minusMonths(1)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = NarratorType.title.copy(color = palette.ink),
                )
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = "${month.year}年${month.monthValue}月",
                    style = NarratorType.body.copy(color = palette.ink, letterSpacing = 1.sp),
                )
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = "›",
                    modifier = Modifier
                        .clickable { onMonthChange(month.plusMonths(1)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = NarratorType.title.copy(color = palette.ink),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { label ->
                    BasicText(
                        text = label,
                        modifier = Modifier.weight(1f),
                        style = NarratorType.meta.copy(color = palette.muted, textAlign = TextAlign.Center),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val firstOffset = month.atDay(1).dayOfWeek.value % 7
            val cells: List<Int?> = List(firstOffset) { null } + (1..month.lengthOfMonth()).toList()
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().height(40.dp)) {
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clickable(enabled = day != null) {
                                    if (day != null) onSelect(month.atDay(day))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (day != null) {
                                val date = month.atDay(day)
                                val chosen = date == selected
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(if (chosen) palette.accent else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = day.toString(),
                                        style = NarratorType.body.copy(
                                            color = if (chosen) palette.paper else palette.ink,
                                            fontSize = 15.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = "取消",
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = NarratorType.body.copy(color = palette.muted),
                )
                Spacer(Modifier.width(8.dp))
                BasicText(
                    text = "跳到那天",
                    modifier = Modifier
                        .background(palette.accent, RoundedCornerShape(8.dp))
                        .clickable(onClick = onConfirm)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    style = NarratorType.body.copy(color = palette.paper),
                )
            }
        }
    }
}

@Composable
private fun TimelineRow(
    story: Story,
    index: Int,
    unread: Boolean,
    dateLabel: String,
    leftSide: Boolean,
    highlighted: Boolean,
    onOpen: () -> Unit,
    onDateClick: () -> Unit,
) {
    val ink = NarratorColors.current.ink
    val rule = NarratorColors.current.rule
    val paper = NarratorColors.current.paper
    val accent = NarratorColors.current.accent
    val accentSoft = NarratorColors.current.accentSoft
    val node = NarratorColors.current.node
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clickable(onClick = onDateClick),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = dateLabel,
                modifier = Modifier
                    .background(paper)
                    .padding(horizontal = 10.dp),
                style = NarratorType.meta.copy(
                    color = NarratorColors.current.muted,
                    letterSpacing = 1.sp,
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val centerX = size.width / 2f
                    drawLine(rule, Offset(centerX, 0f), Offset(centerX, size.height), 1.dp.toPx())
                    val dotY = 20.dp.toPx()
                    when (node) {
                        NodeStyle.RING -> {
                            drawCircle(ink, 5.dp.toPx(), Offset(centerX, dotY))
                            drawCircle(paper, 2.5.dp.toPx(), Offset(centerX, dotY))
                        }
                        NodeStyle.EYE -> {
                            val eye = Path().apply {
                                moveTo(centerX - 9.dp.toPx(), dotY)
                                quadraticBezierTo(centerX, dotY - 7.dp.toPx(), centerX + 9.dp.toPx(), dotY)
                                quadraticBezierTo(centerX, dotY + 7.dp.toPx(), centerX - 9.dp.toPx(), dotY)
                                close()
                            }
                            drawPath(eye, accent, style = Stroke(width = 1.2.dp.toPx()))
                            drawCircle(accent, 2.4.dp.toPx(), Offset(centerX, dotY))
                        }
                        NodeStyle.DIAMOND -> {
                            val r = 7.dp.toPx()
                            val diamond = Path().apply {
                                moveTo(centerX, dotY - r)
                                lineTo(centerX + r * 0.7f, dotY)
                                lineTo(centerX, dotY + r)
                                lineTo(centerX - r * 0.7f, dotY)
                                close()
                            }
                            drawPath(diamond, accent, style = Stroke(width = 1.5.dp.toPx()))
                        }
                        NodeStyle.SPIRAL -> {
                            val r = 7.dp.toPx()
                            drawArc(
                                color = accent,
                                startAngle = 20f,
                                sweepAngle = 290f,
                                useCenter = false,
                                topLeft = Offset(centerX - r, dotY - r),
                                size = Size(r * 2, r * 2),
                                style = Stroke(width = 1.4.dp.toPx()),
                            )
                            drawArc(
                                color = accent,
                                startAngle = 200f,
                                sweepAngle = 250f,
                                useCenter = false,
                                topLeft = Offset(centerX - r * 0.5f, dotY - r * 0.5f),
                                size = Size(r, r),
                                style = Stroke(width = 1.4.dp.toPx()),
                            )
                        }
                        NodeStyle.BOLT -> {
                            val r = 8.dp.toPx()
                            val bolt = Path().apply {
                                moveTo(centerX - r * 0.25f, dotY - r)
                                lineTo(centerX + r * 0.55f, dotY - r * 0.1f)
                                lineTo(centerX + r * 0.1f, dotY - r * 0.1f)
                                lineTo(centerX + r * 0.3f, dotY + r)
                                lineTo(centerX - r * 0.55f, dotY + r * 0.1f)
                                lineTo(centerX - r * 0.1f, dotY + r * 0.1f)
                                close()
                            }
                            drawPath(bolt, accent)
                        }
                        NodeStyle.STAR -> {
                            val r = 8.dp.toPx()
                            val star = Path()
                            for (index in 0 until 10) {
                                val angle = Math.toRadians((index * 36 - 90).toDouble())
                                val radius = if (index % 2 == 0) r else r * 0.42f
                                val x = centerX + radius * cos(angle).toFloat()
                                val y = dotY + radius * sin(angle).toFloat()
                                if (index == 0) star.moveTo(x, y) else star.lineTo(x, y)
                            }
                            star.close()
                            drawPath(star, accent)
                        }
                        NodeStyle.SPARK -> {
                            val r = 8.dp.toPx()
                            val spark = Path().apply {
                                moveTo(centerX, dotY - r)
                                quadraticBezierTo(centerX + r * 0.15f, dotY - r * 0.15f, centerX + r, dotY)
                                quadraticBezierTo(centerX + r * 0.15f, dotY + r * 0.15f, centerX, dotY + r)
                                quadraticBezierTo(centerX - r * 0.15f, dotY + r * 0.15f, centerX - r, dotY)
                                quadraticBezierTo(centerX - r * 0.15f, dotY - r * 0.15f, centerX, dotY - r)
                                close()
                            }
                            drawPath(spark, accent)
                        }
                        NodeStyle.SEED -> {
                            drawCircle(accent, 3.4.dp.toPx(), Offset(centerX, dotY))
                            drawCircle(paper, 1.2.dp.toPx(), Offset(centerX - 1.dp.toPx(), dotY - 1.dp.toPx()))
                        }
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (highlighted) accentSoft else Color.Transparent,
                        RoundedCornerShape(10.dp),
                    )
                    .clickable(onClick = onOpen)
                    .padding(top = 8.dp, bottom = 30.dp),
            ) {
                Box(
                    modifier = Modifier.weight(1f).padding(end = 18.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    if (leftSide) {
                        TitleBlock(story, index, unread, alignEnd = true)
                    } else {
                        ExcerptBlock(story, alignEnd = true)
                    }
                }
                Spacer(Modifier.width(36.dp))
                Box(
                    modifier = Modifier.weight(1f).padding(start = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (leftSide) {
                        ExcerptBlock(story, alignEnd = false)
                    } else {
                        TitleBlock(story, index, unread, alignEnd = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleBlock(story: Story, index: Int, unread: Boolean, alignEnd: Boolean) {
    val ink = NarratorColors.current.ink
    val accent = NarratorColors.current.accent
    val soft = NarratorColors.current.accentSoft
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(1.dp, accent, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "%02d".format(index + 1),
                style = NarratorType.label.copy(color = accent, letterSpacing = 1.sp),
            )
        }
        Spacer(Modifier.height(10.dp))
        BasicText(
            text = story.title,
            style = NarratorType.title.copy(
                color = ink,
                textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
            ),
        )
        if (unread) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .background(soft, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.unread),
                    style = NarratorType.label.copy(color = accent),
                )
            }
        }
    }
}

@Composable
private fun ExcerptBlock(story: Story, alignEnd: Boolean) {
    BasicText(
        text = story.excerpt,
        modifier = Modifier.padding(top = 30.dp),
        style = NarratorType.excerpt.copy(
            color = NarratorColors.current.secondary,
            textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
        ),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun NowMarker(active: Boolean) {
    val ink = NarratorColors.current.ink
    val accent = NarratorColors.current.accent
    val rule = NarratorColors.current.rule
    val muted = NarratorColors.current.muted
    val transition = rememberInfiniteTransition(label = "nowMarker")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "nowPulse",
    )
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 30.dp)
                .height(48.dp)
                .drawBehind {
                    val centerX = size.width / 2f
                    drawLine(rule, Offset(centerX, 0f), Offset(centerX, size.height), 1.dp.toPx())
                },
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(8.dp)
                    .alpha(if (active) pulse else 1f)
                    .background(accent, CircleShape),
            )
            BasicText(
                text = if (active) "现在 · 正在生成中…" else "现在",
                modifier = Modifier.align(Alignment.Center).offset(x = 30.dp),
                style = NarratorType.meta.copy(color = accent, letterSpacing = 2.sp),
            )
        }
        BasicText(
            text = "继续记录，新的篇章会接在这里",
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
            style = NarratorType.meta.copy(
                color = muted,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun RetryRow(failed: Int, onRetry: () -> Unit) {
    BasicText(
        text = stringResource(R.string.timeline_failed, failed),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRetry)
            .padding(vertical = 12.dp),
        style = NarratorType.meta.copy(
            color = NarratorColors.current.secondary,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center,
        ),
    )
}

@Composable
private fun RecordGuideHint(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = NarratorColors.current
    Column(
        modifier = modifier
            .background(palette.accentSoft, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        BasicText(
            text = "下一步",
            style = NarratorType.label.copy(color = palette.accent, letterSpacing = 2.sp),
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = "点下面的「记录」，说第一句话",
            style = NarratorType.body.copy(color = palette.ink),
        )
        BasicText(
            text = "↓ 记录",
            style = NarratorType.meta.copy(color = palette.accent),
        )
    }
}

@Composable
private fun BottomBar(onRecord: () -> Unit, onAsk: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val paper = NarratorColors.current.paper
    val ink = NarratorColors.current.ink
    val secondary = NarratorColors.current.secondary
    val rule = NarratorColors.current.rule
    val accent = NarratorColors.current.accent
    Column(modifier.fillMaxWidth().background(paper)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).clickable(onClick = onRecord),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(52.dp).background(accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        colorFilter = ColorFilter.tint(paper),
                    )
                }
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = stringResource(R.string.recording_title),
                    style = NarratorType.meta.copy(color = ink, letterSpacing = 2.sp),
                )
            }
            BarAction(R.drawable.ic_ask, stringResource(R.string.header_ask), secondary, Modifier.weight(1f), onAsk)
            BarAction(R.drawable.ic_settings, stringResource(R.string.settings_title), secondary, Modifier.weight(1f), onSettings)
        }
    }
}

@Composable
private fun BarAction(
    icon: Int,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(tint),
        )
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = label,
            style = NarratorType.meta.copy(color = tint, letterSpacing = 2.sp),
        )
    }
}

@Composable
private fun EntryButton(text: String, filled: Boolean, onClick: () -> Unit) {
    val ink = NarratorColors.current.ink
    val paper = NarratorColors.current.paper
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .width(200.dp)
            .height(48.dp)
            .then(
                if (filled) Modifier.background(ink, shape) else Modifier.border(1.dp, ink, shape),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = NarratorType.button.copy(color = if (filled) paper else ink),
        )
    }
}

















