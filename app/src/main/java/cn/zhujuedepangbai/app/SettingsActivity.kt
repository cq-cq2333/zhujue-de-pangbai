package cn.zhujuedepangbai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zhujuedepangbai.app.inference.ApiConfig
import cn.zhujuedepangbai.app.inference.ApiGeneration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 生成 API 设置：Base URL / 模型名明文，API Key 由 Keystore 加密存储。 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SettingsScreen(intent.getBooleanExtra(EXTRA_FROM_ONBOARDING, false)) }
    }

    companion object {
        /** 新手引导「去配置」进入：保存后气泡引导返回继续。 */
        const val EXTRA_FROM_ONBOARDING = "from_onboarding"
    }
}

@Composable
private fun SettingsScreen(fromOnboarding: Boolean = false) {
    val context = LocalContext.current
    val settings = remember { ApiSettings(context) }
    val styleSettings = remember { StyleSettings(context) }
    val scope = rememberCoroutineScope()
    val ink = colorResource(R.color.ink)
    val secondary = colorResource(R.color.secondary_ink)
    val paper = colorResource(R.color.paper)
    val rule = colorResource(R.color.rule)

    var baseUrl by remember { mutableStateOf(settings.baseUrl()) }
    var model by remember { mutableStateOf(settings.model()) }
    var apiKey by remember { mutableStateOf("") }
    var status by remember {
        mutableStateOf(
            if (settings.isConfigured()) context.getString(R.string.settings_configured)
            else context.getString(R.string.settings_not_configured),
        )
    }
    var busy by remember { mutableStateOf(false) }
    var savedNow by remember { mutableStateOf(false) }
    var providerId by remember { mutableStateOf(settings.providerId()) }
    var defaultPresetId by remember { mutableStateOf(styleSettings.defaultPresetId()) }
    var expandedPreset by remember { mutableStateOf("") }
    var protagonist by remember { mutableStateOf(styleSettings.protagonist()) }
    var person by remember { mutableStateOf(styleSettings.person()) }
    var night by remember { mutableStateOf(styleSettings.night()) }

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
                text = stringResource(R.string.settings_title),
                modifier = Modifier.semantics { heading() },
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                ),
            )
            Spacer(Modifier.height(20.dp))
            FieldLabel(stringResource(R.string.settings_appearance))
            Row {
                listOf(false to R.string.settings_day, true to R.string.settings_night).forEach { (value, label) ->
                    val selected = night == value
                    BasicText(
                        text = stringResource(label),
                        modifier = Modifier
                            .clickable {
                                night = value
                                styleSettings.setNight(value)
                            }
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(rule, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                } else {
                                    Modifier
                                        .border(1.dp, rule, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                },
                            ),
                        style = TextStyle(
                            color = if (selected) ink else secondary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = stringResource(R.string.settings_appearance_note),
                style = TextStyle(color = secondary, fontSize = 12.sp),
            )
            Spacer(Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.settings_provider))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                ApiProviders.all.forEach { provider ->
                    val selected = provider.id == providerId
                    BasicText(
                        text = provider.name,
                        modifier = Modifier
                            .clickable {
                                providerId = provider.id
                                if (provider.id != ApiProviders.CUSTOM_ID) {
                                    baseUrl = provider.baseUrl
                                    model = provider.defaultModel
                                }
                            }
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(rule, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                } else {
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                },
                            ),
                        style = TextStyle(
                            color = if (selected) ink else secondary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = stringResource(R.string.settings_provider_hint),
                style = TextStyle(color = secondary, fontSize = 12.sp),
            )
            Spacer(Modifier.height(12.dp))
            FieldLabel(stringResource(R.string.settings_base_url))
            SettingsField(value = baseUrl, onValueChange = { baseUrl = it })
            Spacer(Modifier.height(14.dp))
            FieldLabel(stringResource(R.string.settings_api_key))
            SettingsField(
                value = apiKey,
                onValueChange = { apiKey = it },
                hint = stringResource(R.string.settings_key_hint),
                password = true,
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel(stringResource(R.string.settings_model))
            SettingsField(value = model, onValueChange = { model = it })
            Spacer(Modifier.height(20.dp))
            Row {
                SettingsButton(stringResource(R.string.settings_save), filled = true) {
                    settings.save(baseUrl, apiKey, model, providerId)
                    apiKey = ""
                    status = context.getString(R.string.settings_saved)
                    savedNow = true
                }
                Box(Modifier.padding(start = 12.dp)) {
                    SettingsButton(stringResource(R.string.settings_test), filled = false, enabled = !busy) {
                        val key = if (apiKey.isBlank()) settings.apiKey() ?: "" else apiKey.trim()
                        if (baseUrl.isBlank() || key.isBlank() || model.isBlank()) {
                            status = context.getString(R.string.settings_not_configured)
                        } else {
                            busy = true
                            status = context.getString(R.string.settings_testing)
                            scope.launch {
                                val message = runCatching {
                                    withContext(Dispatchers.IO) {
                                        ApiGeneration(ApiConfig(baseUrl.trim(), key, model.trim())).testConnection()
                                    }
                                }.fold(
                                    onSuccess = { context.getString(R.string.settings_ok) },
                                    onFailure = { it.message ?: context.getString(R.string.settings_failed) },
                                )
                                status = message
                                busy = false
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            BasicText(
                text = status,
                style = TextStyle(color = secondary, fontSize = 14.sp, lineHeight = 21.sp),
            )
            if (fromOnboarding) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorResource(R.color.accent_soft), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                ) {
                    BasicText(
                        text = stringResource(
                            if (savedNow) R.string.settings_onboarding_saved
                            else R.string.settings_onboarding_hint,
                        ),
                        style = TextStyle(color = ink, fontSize = 14.sp, lineHeight = 21.sp),
                    )
                    if (savedNow) {
                        Spacer(Modifier.height(10.dp))
                        SettingsButton(stringResource(R.string.settings_onboarding_back), filled = true) {
                            (context as? android.app.Activity)?.finish()
                        }
                    }
                }
            }
            Spacer(Modifier.height(1.dp).fillMaxWidth().background(rule))
            Spacer(Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.settings_note),
                style = TextStyle(color = secondary, fontSize = 13.sp, lineHeight = 20.sp),
            )
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(rule))
            Spacer(Modifier.height(16.dp))
            BasicText(
                text = stringResource(R.string.settings_continuity_title),
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(12.dp))
            FieldLabel(stringResource(R.string.settings_protagonist))
            SettingsField(
                value = protagonist,
                onValueChange = {
                    protagonist = it
                    styleSettings.setContinuity(protagonist, person)
                },
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel(stringResource(R.string.settings_person))
            SettingsField(
                value = person,
                onValueChange = {
                    person = it
                    styleSettings.setContinuity(protagonist, person)
                },
            )
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(rule))
            Spacer(Modifier.height(16.dp))
            BasicText(
                text = stringResource(R.string.settings_style_title),
                style = TextStyle(
                    color = ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(4.dp))
            BasicText(
                text = stringResource(
                    R.string.settings_style_default,
                    StylePresets.byId(defaultPresetId).name,
                ),
                style = TextStyle(color = secondary, fontSize = 13.sp),
            )
            StylePresets.all.forEach { preset ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            BasicText(
                                text = preset.name,
                                style = TextStyle(color = ink, fontSize = 15.sp),
                            )
                            BasicText(
                                text = "${preset.genre} · ${preset.tone}",
                                style = TextStyle(color = secondary, fontSize = 12.sp),
                            )
                        }
                        BasicText(
                            text = stringResource(R.string.settings_style_try),
                            modifier = Modifier
                                .clickable {
                                    expandedPreset = if (expandedPreset == preset.id) "" else preset.id
                                }
                                .padding(6.dp),
                            style = TextStyle(color = ink, fontSize = 13.sp),
                        )
                        BasicText(
                            text = stringResource(
                                if (preset.id == defaultPresetId) R.string.settings_style_current
                                else R.string.settings_style_set_default,
                            ),
                            modifier = Modifier
                                .clickable(enabled = preset.id != defaultPresetId) {
                                    styleSettings.setDefaultPreset(preset.id)
                                    defaultPresetId = preset.id
                                }
                                .padding(6.dp),
                            style = TextStyle(
                                color = if (preset.id == defaultPresetId) secondary else ink,
                                fontSize = 13.sp,
                            ),
                        )
                    }
                    if (expandedPreset == preset.id) {
                        Spacer(Modifier.height(6.dp))
                        BasicText(
                            text = preset.sample,
                            style = TextStyle(color = ink, fontSize = 14.sp, lineHeight = 22.sp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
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
private fun SettingsField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String = "",
    password: Boolean = false,
) {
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
            singleLine = true,
            textStyle = TextStyle(color = ink, fontSize = 15.sp),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions.Default,
            cursorBrush = SolidColor(ink),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty() && hint.isNotEmpty()) {
                    BasicText(text = hint, style = TextStyle(color = rule, fontSize = 15.sp))
                }
                inner()
            },
        )
    }
}

@Composable
private fun SettingsButton(text: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val ink = colorResource(R.color.ink)
    val paper = colorResource(R.color.paper)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .height(44.dp)
            .widthIn(min = 110.dp)
            .then(
                if (filled) Modifier.background(if (enabled) ink else colorResource(R.color.rule), shape)
                else Modifier.border(1.dp, if (enabled) ink else colorResource(R.color.rule), shape),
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

