package cn.zhujuedepangbai.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zhujuedepangbai.app.ui.NarratorType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 新用户引导：绑定声纹 → 选体裁 → 用该体裁生成「绑定过程」首章 → 进入首页。 */
class OnboardingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ChapterQueue.configure(applicationContext)
        val store = RecordingStore(this)
        if (store.doneChapters().isNotEmpty()) {
            markDone()
            startMain()
            return
        }
        val start = if (SpeakerProfile(this).exists()) STEP_TIPS else STEP_BIND
        setContent { OnboardingGate(initialStep = start) }
    }

    private fun markDone() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()
        RecordingGuide.request(this)
    }

    private fun startMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        const val PREFS = "onboarding"
        const val KEY_DONE = "done"
        const val STEP_BIND = 0
        const val STEP_GENRE = 1
        const val STEP_GENERATING = 2
        const val STEP_DONE = 3
        const val STEP_FAILED = 4
        const val STEP_TIPS = 5

        const val SOURCE =
            "今天第一次打开《主角的旁白》。我对着手机读了十秒钟，绑定了自己的声音。" +
                "从今天起，我想把发生的事记下来，写成故事。"
    }
}

@Composable
private fun OnboardingGate(initialStep: Int) {
    val context = LocalContext.current
    val settings = remember { ApiSettings(context) }
    var ready by remember { mutableStateOf(ModelInstaller.isReady(context)) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var apiReady by remember { mutableStateOf(settings.isConfigured()) }

    LaunchedEffect(attempt) {
        if (!ready) {
            failed = false
            ready = withContext(Dispatchers.IO) { ModelInstaller.ensure(context).isSuccess }
            failed = !ready
        }
    }
    LaunchedEffect(ready, apiReady) {
        while (ready && !apiReady) {
            delay(600)
            apiReady = settings.isConfigured()
        }
    }

    when {
        !ready -> OnboardingNotice(
            title = stringResource(R.string.onboarding_prepare_title),
            body = stringResource(R.string.onboarding_prepare_body),
            action = if (failed) stringResource(R.string.onboarding_retry) else null,
            onAction = { attempt++ },
        )
        !apiReady -> OnboardingNotice(
            title = stringResource(R.string.onboarding_api_title),
            body = stringResource(R.string.onboarding_api_body),
            action = stringResource(R.string.onboarding_api_action),
            onAction = {
                context.startActivity(
                    Intent(context, SettingsActivity::class.java)
                        .putExtra(SettingsActivity.EXTRA_FROM_ONBOARDING, true),
                )
            },
        )
        else -> OnboardingScreen(initialStep = initialStep)
    }
}

@Composable
private fun OnboardingNotice(title: String, body: String, action: String?, onAction: () -> Unit) {
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val accent = colorResource(R.color.accent)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .widthIn(min = 36.dp, max = 36.dp)
                .height(3.dp)
                .background(accent, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.height(18.dp))
        BasicText(
            text = title,
            style = NarratorType.display.copy(color = ink, letterSpacing = 2.sp),
        )
        Spacer(Modifier.height(12.dp))
        BasicText(
            text = body,
            style = NarratorType.body.copy(color = secondary),
        )
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            PrimaryButton(text = action, onClick = onAction)
        }
    }
}

@Composable
private fun OnboardingScreen(initialStep: Int) {
    val context = LocalContext.current
    val store = remember { RecordingStore(context) }
    val paper = colorResource(R.color.paper)
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    var step by remember { mutableStateOf(initialStep) }
    var chosen by remember { mutableStateOf<StylePreset?>(null) }
    var status by remember { mutableStateOf("") }

    val binder = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (SpeakerProfile(context).exists()) step = OnboardingActivity.STEP_TIPS
        else status = context.getString(R.string.onboarding_need_bind)
    }

    LaunchedEffect(step) {
        if (step != OnboardingActivity.STEP_GENERATING) return@LaunchedEffect
        while (true) {
            delay(1500)
            when {
                store.doneChapters().isNotEmpty() -> {
                    context.getSharedPreferences(OnboardingActivity.PREFS, android.content.Context.MODE_PRIVATE)
                        .edit().putBoolean(OnboardingActivity.KEY_DONE, true).apply()
                    RecordingGuide.request(context)
                    step = OnboardingActivity.STEP_DONE
                    return@LaunchedEffect
                }
                store.pendingChapterCount() == 0 && store.failedChapterCount() > 0 -> {
                    step = OnboardingActivity.STEP_FAILED
                    return@LaunchedEffect
                }
            }
        }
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
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            BasicText(
                text = stringResource(R.string.app_name),
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(Modifier.height(30.dp))
            when (step) {
                OnboardingActivity.STEP_BIND -> {
                    SectionTitle(stringResource(R.string.onboarding_bind_title))
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = stringResource(R.string.onboarding_bind_body),
                        style = TextStyle(color = secondary, fontSize = 15.sp, lineHeight = 24.sp),
                    )
                    Spacer(Modifier.height(24.dp))
                    PrimaryButton(stringResource(R.string.onboarding_bind_action)) {
                        binder.launch(Intent(context, EnrollmentActivity::class.java))
                    }
                    if (status.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        BasicText(status, style = TextStyle(color = secondary, fontSize = 13.sp))
                    }
                }
                OnboardingActivity.STEP_TIPS -> {
                    SectionTitle(stringResource(R.string.onboarding_tips_title))
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = stringResource(R.string.onboarding_tips_body),
                        style = TextStyle(color = secondary, fontSize = 14.sp, lineHeight = 22.sp),
                    )
                    Spacer(Modifier.height(14.dp))
                    listOf(
                        R.string.onboarding_tip_lock,
                        R.string.onboarding_tip_battery,
                        R.string.onboarding_tip_autostart,
                    ).forEach { tip ->
                        BasicText(
                            text = stringResource(tip),
                            style = TextStyle(color = ink, fontSize = 15.sp, lineHeight = 26.sp),
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(stringResource(R.string.onboarding_tips_settings)) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    BasicText(
                        text = stringResource(R.string.onboarding_tips_continue),
                        modifier = Modifier
                            .clickable { step = OnboardingActivity.STEP_GENRE }
                            .padding(vertical = 8.dp),
                        style = TextStyle(color = secondary, fontSize = 14.sp),
                    )
                }
                OnboardingActivity.STEP_GENRE -> {
                    SectionTitle(stringResource(R.string.onboarding_genre_title))
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        text = stringResource(R.string.onboarding_genre_body),
                        style = TextStyle(color = secondary, fontSize = 14.sp, lineHeight = 22.sp),
                    )
                    Spacer(Modifier.height(18.dp))
                    StylePresets.all.forEach { preset ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chosen = preset
                                    val queued = store.enqueueInitialChapter(
                                        OnboardingActivity.SOURCE,
                                        preset.id,
                                        System.currentTimeMillis(),
                                    )
                                    if (queued != null) {
                                        ChapterQueue.kick()
                                        step = OnboardingActivity.STEP_GENERATING
                                    } else {
                                        step = OnboardingActivity.STEP_FAILED
                                    }
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            BasicText(
                                text = preset.name,
                                style = TextStyle(color = ink, fontSize = 16.sp),
                            )
                            BasicText(
                                text = "${preset.genre} · ${preset.tone}",
                                style = TextStyle(color = secondary, fontSize = 12.sp),
                            )
                        }
                    }
                }
                OnboardingActivity.STEP_GENERATING -> {
                    Generating(chosen?.name.orEmpty())
                }
                OnboardingActivity.STEP_DONE -> {
                    SectionTitle(stringResource(R.string.onboarding_done))
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(stringResource(R.string.onboarding_enter)) {
                        context.startActivity(Intent(context, MainActivity::class.java))
                        (context as? android.app.Activity)?.finish()
                    }
                }
                else -> {
                    SectionTitle(stringResource(R.string.onboarding_failed))
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(stringResource(R.string.onboarding_retry)) {
                        store.retryFailedChapters()
                        ChapterQueue.kick()
                        step = OnboardingActivity.STEP_GENERATING
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    BasicText(
        text = text,
        style = TextStyle(
            color = colorResource(R.color.ink),
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 30.sp,
        ),
    )
}

@Composable
private fun Generating(styleName: String) {
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val transition = rememberInfiniteTransition(label = "generating")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "pulse",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .graphicsLayer { alpha = pulse }
                .background(ink, CircleShape),
        )
        Spacer(Modifier.height(0.dp))
        BasicText(
            text = stringResource(R.string.onboarding_generating),
            modifier = Modifier.padding(start = 10.dp),
            style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 24.sp),
        )
    }
    if (styleName.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = "写法：$styleName",
            style = TextStyle(color = secondary, fontSize = 13.sp),
        )
    }
    Spacer(Modifier.height(12.dp))
    BasicText(
        text = stringResource(R.string.onboarding_generating_hint),
        style = TextStyle(color = secondary, fontSize = 13.sp, lineHeight = 20.sp),
    )
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    val ink = colorResource(R.color.ink)
    val paper = colorResource(R.color.paper)
    Box(
        modifier = Modifier
            .height(48.dp)
            .background(ink, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text = text, style = TextStyle(color = paper, fontSize = 16.sp))
    }
}


