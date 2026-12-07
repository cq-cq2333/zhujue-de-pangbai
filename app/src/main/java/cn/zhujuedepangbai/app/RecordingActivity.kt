package cn.zhujuedepangbai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.zhujuedepangbai.app.capture.CaptureService
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RecordingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RecordingScreen(
                autoStart = intent.getBooleanExtra(EXTRA_AUTO_START, false),
                noteInitiallyOpen = intent.getBooleanExtra(EXTRA_OPEN_NOTE, false),
                guideStart = intent.getBooleanExtra(EXTRA_GUIDE_START, false),
            )
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "auto_start"
        const val EXTRA_OPEN_NOTE = "open_note"
        const val EXTRA_GUIDE_START = "guide_start"
    }
}

@Composable
private fun RecordingScreen(autoStart: Boolean = false, noteInitiallyOpen: Boolean = false, guideStart: Boolean = false) {
    val context = LocalContext.current
    val state by CaptureService.state.collectAsStateWithLifecycle()
    val store = remember { RecordingStore(context.applicationContext) }
    val settings = remember {
        context.getSharedPreferences("recording_settings", Context.MODE_PRIVATE)
    }
    var entries by remember { mutableStateOf(store.recentEntries()) }
    var drafts by remember { mutableStateOf(store.drafts()) }
    var audios by remember { mutableStateOf(store.audioSessions()) }
    var keepAudio by remember {
        mutableStateOf(settings.getBoolean(RecordingPolicy.KEEP_AUDIO_PREF, false))
    }
    var noteOpen by remember { mutableStateOf(noteInitiallyOpen) }
    var showGuide by remember { mutableStateOf(guideStart) }
    val speakerProfile = remember { SpeakerProfile(context) }
    var deleteTarget by remember { mutableStateOf<RecordingEntry?>(null) }
    var deleteImpact by remember { mutableStateOf(0 to 0) }
    var speakerTarget by remember { mutableStateOf<RecordingEntry?>(null) }
    var permissionMessage by remember { mutableStateOf("") }

    val reload = {
        entries = store.recentEntries()
        drafts = store.drafts()
        audios = store.audioSessions()
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.RECORD_AUDIO] == true) {
            startCapture(context)
        } else {
            permissionMessage = context.getString(R.string.recording_permission_needed)
        }
    }

    val requestStart = {
        val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) {
            wanted += Manifest.permission.POST_NOTIFICATIONS
        }
        val missing = wanted.filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startCapture(context) else permissionLauncher.launch(missing.toTypedArray())
    }

    LaunchedEffect(autoStart) {
        if (autoStart) requestStart()
    }

    LaunchedEffect(Unit) {
        ChapterQueue.configure(context.applicationContext)
    }

    LaunchedEffect(state.finals.size, state.active) {
        reload()
        ChapterQueue.kick()
    }

    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val paper = colorResource(R.color.paper)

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
                .fillMaxSize(),
        ) {
            BasicText(
                text = stringResource(R.string.recording_title),
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 18.dp)
                    .semantics { heading() },
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                ),
            )
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(colorResource(R.color.rule)))
            if (RecordingPolicy.firstRecordBanner(
                    showGuide,
                    state.active,
                    entries.any { it.kind == "transcript" || it.kind == "draft" },
                )
            ) {
                BasicText(
                    text = "点下面的「开始记录」，说今天发生的事。",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .background(colorResource(R.color.accent_soft), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    style = TextStyle(color = ink, fontFamily = FontFamily.Serif, fontSize = 14.sp),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                BasicText(
                    text = if (state.active) {
                        "${state.status} · 已采集 ${state.durationMs} ms · 积压 ${state.backlogMs} ms"
                    } else {
                        state.status
                    },
                    style = TextStyle(color = secondary, fontSize = 14.sp, lineHeight = 20.sp),
                )
                if (permissionMessage.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicText(
                            text = permissionMessage,
                            style = TextStyle(color = secondary, fontSize = 13.sp),
                        )
                        Spacer(Modifier.width(8.dp))
                        BasicText(
                            text = stringResource(R.string.recording_open_settings),
                            modifier = Modifier
                                .clickable {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}"),
                                        ),
                                    )
                                }
                                .padding(4.dp),
                            style = TextStyle(color = ink, fontSize = 13.sp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.active) {
                        ActionButton(stringResource(R.string.recording_pause), filled = true) {
                            context.startService(
                                Intent(context, CaptureService::class.java).setAction(CaptureService.STOP),
                            )
                        }
                    } else {
                        ActionButton(stringResource(R.string.recording_start), filled = true) {
                            requestStart()
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    ActionButton(stringResource(R.string.recording_note), filled = false) {
                        noteOpen = true
                    }
                }
                Spacer(Modifier.height(6.dp))
                BasicText(
                    text = stringResource(
                        if (keepAudio) R.string.recording_keep_audio_on else R.string.recording_keep_audio_off,
                    ),
                    modifier = Modifier
                        .clickable {
                            keepAudio = !keepAudio
                            settings.edit().putBoolean(RecordingPolicy.KEEP_AUDIO_PREF, keepAudio).apply()
                        }
                        .padding(vertical = 6.dp),
                    style = TextStyle(color = secondary, fontSize = 14.sp),
                )
                BasicText(
                    text = stringResource(R.string.recording_manual_chapter),
                    modifier = Modifier
                        .clickable {
                            val queued = store.enqueueCurrentEvent(System.currentTimeMillis())
                            permissionMessage = context.getString(
                                if (queued) R.string.recording_manual_queued
                                else R.string.recording_manual_empty,
                            )
                            ChapterQueue.kick()
                            reload()
                        }
                        .padding(vertical = 6.dp),
                    style = TextStyle(color = secondary, fontSize = 14.sp),
                )
                BasicText(
                    text = stringResource(R.string.recording_merge_events),
                    modifier = Modifier
                        .clickable {
                            val merged = store.mergeLatestEvents()
                            permissionMessage = context.getString(
                                if (merged) R.string.recording_event_updated
                                else R.string.recording_event_failed,
                            )
                            reload()
                        }
                        .padding(vertical = 6.dp),
                    style = TextStyle(color = secondary, fontSize = 14.sp),
                )
                BasicText(
                    text = stringResource(R.string.speaker_entry) + " · " + stringResource(
                        if (speakerProfile.exists()) R.string.speaker_bound else R.string.speaker_unbound,
                    ),
                    modifier = Modifier
                        .clickable {
                            context.startActivity(Intent(context, EnrollmentActivity::class.java))
                        }
                        .padding(vertical = 6.dp),
                    style = TextStyle(color = secondary, fontSize = 14.sp),
                )
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(colorResource(R.color.rule)))
            if (drafts.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    BasicText(
                        text = "${stringResource(R.string.recording_drafts_title)}（${drafts.size}）",
                        style = TextStyle(color = secondary, fontSize = 13.sp, letterSpacing = 1.sp),
                    )
                    drafts.forEach { draft ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            BasicText(
                                text = draft.text,
                                style = TextStyle(color = ink, fontSize = 14.sp, lineHeight = 21.sp),
                                maxLines = 2,
                            )
                            Row {
                                BasicText(
                                    text = stringResource(R.string.recording_promote),
                                    modifier = Modifier
                                        .clickable {
                                            store.promoteDraft(draft.id)
                                            reload()
                                        }
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    style = TextStyle(color = ink, fontSize = 13.sp),
                                )
                                Spacer(Modifier.width(16.dp))
                                BasicText(
                                    text = stringResource(R.string.recording_delete),
                                    modifier = Modifier
                                        .clickable {
                                            store.deleteEntry(draft.id)
                                            reload()
                                        }
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    style = TextStyle(color = secondary, fontSize = 13.sp),
                                )
                            }
                        }
                    }
                }
            }
            if (audios.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    BasicText(
                        text = stringResource(R.string.recording_audio_title),
                        style = TextStyle(color = secondary, fontSize = 13.sp, letterSpacing = 1.sp),
                    )
                    audios.forEach { audio ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(
                                text = "${formatTime(audio.startedAt)} · ${stringResource(R.string.recording_audio_item)}",
                                modifier = Modifier.weight(1f),
                                style = TextStyle(color = ink, fontSize = 14.sp),
                            )
                            BasicText(
                                text = stringResource(R.string.recording_delete_audio),
                                modifier = Modifier
                                    .clickable {
                                        audio.audioPath?.let { File(it).delete() }
                                        store.clearAudioPath(audio.id)
                                        reload()
                                    }
                                    .padding(4.dp),
                                style = TextStyle(color = secondary, fontSize = 13.sp),
                            )
                        }
                    }
                }
            }
            if (entries.isEmpty()) {
                BasicText(
                    text = stringResource(R.string.recording_entries_empty),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                    style = TextStyle(color = secondary, fontSize = 15.sp, lineHeight = 24.sp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 24.dp,
                        vertical = 16.dp,
                    ),
                ) {
                    items(entries, key = { it.id }) { entry ->
                        EntryRow(
                            entry = entry,
                            onToggleImportant = {
                                store.setImportant(entry.id, !entry.important)
                                reload()
                            },
                            onSplit = {
                                val updated = store.splitEventAtEntry(entry.id)
                                permissionMessage = context.getString(
                                    if (updated) R.string.recording_event_updated
                                    else R.string.recording_event_failed,
                                )
                                reload()
                            },
                            onDelete = {
                                deleteImpact = store.impactOfEntry(entry.id)
                                deleteTarget = entry
                            },
                            onSpeaker = { speakerTarget = entry },
                        )
                    }
                }
            }
        }
    }

    if (noteOpen) {
        NoteDialog(
            onDismiss = { noteOpen = false },
            onSave = { text ->
                store.addNote(text, System.currentTimeMillis())
                entries = store.recentEntries()
                noteOpen = false
            },
        )
    }

    deleteTarget?.let { target ->
        Dialog(onDismissRequest = { deleteTarget = null }) {
            Column(
                modifier = Modifier
                    .background(paper, RoundedCornerShape(12.dp))
                    .padding(20.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.recording_delete_entry),
                    style = TextStyle(
                        color = ink,
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                BasicText(
                    text = stringResource(
                        R.string.recording_delete_impact,
                        deleteImpact.first,
                        deleteImpact.second,
                    ),
                    style = TextStyle(color = secondary, fontSize = 14.sp, lineHeight = 21.sp),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    BasicText(
                        text = stringResource(R.string.recording_cancel),
                        modifier = Modifier
                            .clickable { deleteTarget = null }
                            .padding(8.dp),
                        style = TextStyle(color = secondary, fontSize = 15.sp),
                    )
                    BasicText(
                        text = stringResource(R.string.recording_confirm_delete),
                        modifier = Modifier
                            .clickable {
                                store.deleteEntryCascade(target.id)
                                deleteTarget = null
                                reload()
                            }
                            .padding(8.dp),
                        style = TextStyle(color = ink, fontSize = 15.sp),
                    )
                }
            }
        }
    }

    speakerTarget?.let { target ->
        Dialog(onDismissRequest = { speakerTarget = null }) {
            Column(
                modifier = Modifier
                    .background(paper, RoundedCornerShape(12.dp))
                    .padding(20.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.recording_speaker_dialog),
                    style = TextStyle(
                        color = ink,
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                listOf(
                    stringResource(R.string.speaker_protagonist) to stringResource(R.string.speaker_protagonist),
                    stringResource(R.string.speaker_other) to stringResource(R.string.speaker_other),
                    stringResource(R.string.recording_speaker_none) to null,
                ).forEach { (label, value) ->
                    BasicText(
                        text = label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                store.setSpeaker(target.id, value)
                                speakerTarget = null
                                reload()
                            }
                            .padding(vertical = 10.dp),
                        style = TextStyle(color = ink, fontSize = 15.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: RecordingEntry,
    onToggleImportant: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit,
    onSpeaker: () -> Unit,
) {
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val kind = stringResource(
        when (entry.kind) {
            "note" -> R.string.recording_entry_note
            "draft" -> R.string.recording_entry_draft
            else -> R.string.recording_entry_transcript
        },
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        BasicText(
            text = "${if (entry.important) "★ " else ""}${formatTime(entry.startAt)} · $kind" +
                (entry.speaker?.let { " · $it" } ?: ""),
            style = TextStyle(color = secondary, fontSize = 12.sp, letterSpacing = 1.sp),
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = entry.text,
            style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 25.sp),
        )
        if (entry.kind == "transcript" || entry.kind == "note") {
            Row(Modifier.padding(top = 4.dp)) {
                if (entry.kind == "transcript") {
                    BasicText(
                        text = stringResource(
                            if (entry.important) R.string.recording_unmark_important
                            else R.string.recording_mark_important,
                        ),
                        modifier = Modifier
                            .clickable(onClick = onToggleImportant)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        style = TextStyle(color = ink, fontSize = 13.sp),
                    )
                    Spacer(Modifier.width(16.dp))
                    BasicText(
                        text = stringResource(R.string.recording_split_here),
                        modifier = Modifier
                            .clickable(onClick = onSplit)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        style = TextStyle(color = secondary, fontSize = 13.sp),
                    )
                    Spacer(Modifier.width(16.dp))
                    BasicText(
                        text = stringResource(R.string.recording_speaker_edit),
                        modifier = Modifier
                            .clickable(onClick = onSpeaker)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        style = TextStyle(color = secondary, fontSize = 13.sp),
                    )
                    Spacer(Modifier.width(16.dp))
                }
                BasicText(
                    text = stringResource(R.string.recording_confirm_delete),
                    modifier = Modifier
                        .clickable(onClick = onDelete)
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    style = TextStyle(color = secondary, fontSize = 13.sp),
                )
            }
        }
    }
}

@Composable
private fun NoteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val ink = colorResource(R.color.ink)
    val paper = colorResource(R.color.paper)
    var text by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .background(paper, RoundedCornerShape(12.dp))
                .padding(20.dp),
        ) {
            BasicText(
                text = stringResource(R.string.recording_note_hint),
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                textStyle = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 24.sp),
                cursorBrush = SolidColor(ink),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                BasicText(
                    text = stringResource(R.string.recording_note_cancel),
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = TextStyle(color = ink, fontSize = 15.sp),
                )
                BasicText(
                    text = stringResource(R.string.recording_note_save),
                    modifier = Modifier
                        .clickable(enabled = text.isNotBlank()) { onSave(text.trim()) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = TextStyle(color = ink, fontSize = 15.sp),
                )
            }
        }
    }
}

@Composable
private fun ActionButton(text: String, filled: Boolean, onClick: () -> Unit) {
    val ink = colorResource(R.color.ink)
    val paper = colorResource(R.color.paper)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(132.dp)
            .height(46.dp)
            .then(
                if (filled) Modifier.background(ink, shape)
                else Modifier.border(1.dp, ink, shape),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = if (filled) paper else ink, fontSize = 15.sp),
        )
    }
}

private fun startCapture(context: Context) {
    context.startForegroundService(Intent(context, CaptureService::class.java))
}

private val timeFormat = DateTimeFormatter.ofPattern("M月d日 HH:mm:ss")

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormat)


