package cn.zhujuedepangbai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cn.zhujuedepangbai.app.capture.CaptureService
import cn.zhujuedepangbai.app.inference.ApiConfig
import cn.zhujuedepangbai.app.inference.ApiGeneration
import cn.zhujuedepangbai.app.inference.GenerationKind
import cn.zhujuedepangbai.app.inference.Source
import cn.zhujuedepangbai.app.inference.StructuredMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/** Developer-only entry point for the physical-device acceptance run. */
class ProbeActivity : ComponentActivity() {
    private lateinit var page: LinearLayout
    private lateinit var microphoneStatus: TextView
    private lateinit var baseUrlInput: EditText
    private lateinit var apiKeyInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var modelSpinner: Spinner
    private lateinit var modelOptions: ArrayAdapter<String>
    private lateinit var fetchModelsButton: Button
    private lateinit var modeSpinner: Spinner
    private lateinit var configStatus: TextView
    private lateinit var networkStatus: TextView
    private lateinit var source: EditText
    private lateinit var question: EditText
    private lateinit var modelStatus: TextView
    private lateinit var modelOutput: TextView
    private lateinit var start: Button
    private lateinit var pause: Button
    private lateinit var ask: Button
    private lateinit var write: Button
    private lateinit var cancel: Button
    private lateinit var testButton: Button
    private var request: ApiGeneration? = null
    private var testCall: ApiGeneration? = null
    private var modelsCall: ApiGeneration? = null
    private var job: Job? = null
    private var testJob: Job? = null
    private var modelsJob: Job? = null
    private var generationBusy = false
    private var networkAvailable = false
    private var networkStateKnown = false
    private var connectivityManager: ConnectivityManager? = null
    private var adoptedText: String? = null
    private var adoptedId: String? = null

    // 探针阶段临时方案：API Key 以明文存于应用私有 SharedPreferences（仅 /data/data/<pkg> 可读）。
    // S3 迁入 main 源集时必须换成 Android Keystore 加密存储。
    // 纪律：不得把 Key 写进日志、Toast 全文或任何导出文件。
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            launchCapture()
        } else {
            microphoneStatus.text = "需要麦克风权限才能开始记录。"
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runOnUiThread { networkAvailable = true; applyAvailability() }
        }

        override fun onLost(network: Network) {
            runOnUiThread { networkAvailable = hasInternet(); applyAvailability() }
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            runOnUiThread {
                networkAvailable = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                applyAvailability()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val margin = (20 * resources.displayMetrics.density).toInt()
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margin, margin, margin, margin)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(page)
        })
        label("锁屏录音与转写", 22f)
        microphoneStatus = label("")
        start = button("开始记录") {
            val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
            val missing = wanted.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (missing.isEmpty()) launchCapture() else permissions.launch(missing.toTypedArray())
        }
        pause = button("暂停记录") {
            startService(Intent(this, CaptureService::class.java).setAction(CaptureService.STOP))
        }
        label("生成 API", 22f)
        baseUrlInput = input("Base URL，如 https://api.deepseek.com/v1")
        apiKeyInput = input("API Key（仅存本机，不回显）", password = true)
        modelInput = input("模型名，如 deepseek-chat")
        // 保留手填输入框作为兜底；下拉选择仅作便捷填充，两者双向同步。
        fetchModelsButton = button("拉取模型") { fetchModels() }
        modelOptions = ArrayAdapter(this, android.R.layout.simple_spinner_item, mutableListOf<String>())
        modelSpinner = Spinner(this).apply {
            adapter = modelOptions.apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    val value = modelOptions.getItem(position) ?: return
                    // 程序化填充时选中值已写回输入框，比对相同则跳过，避免重复写入与回调风暴。
                    if (value == modelInput.text.toString().trim()) return
                    modelInput.setText(value)
                    prefs.edit().putString(KEY_MODEL, value).apply()
                    refreshConfigStatus()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
            page.addView(this)
        }
        modeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@ProbeActivity, android.R.layout.simple_spinner_item,
                StructuredMode.entries.map { it.name }).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            page.addView(this)
        }
        button("保存配置") { saveConfig() }
        testButton = button("连接测试") { testConnection() }
        // 真机验收引导气泡：以新手引导来源打开设置页
        button("设置页（引导气泡）") {
            startActivity(
                Intent(this, SettingsActivity::class.java)
                    .putExtra(SettingsActivity.EXTRA_FROM_ONBOARDING, true),
            )
        }
        configStatus = label("未配置")
        networkStatus = label("")
        source = EditText(this).apply {
            hint = "写下要验证的素材，或采用上方定稿"
            minLines = 2
            setText(savedInstanceState?.getString("source"))
            page.addView(this)
        }
        button("采用定稿") {
            val finals = CaptureService.state.value.finals
            val text = finals.joinToString("\n")
            if (text.isBlank()) modelStatus.text = "当前没有定稿。"
            else {
                source.setText(text)
                adoptedText = text
                // 稳定素材 ID：同一组定稿始终得到同一编号，供 sources 引用校验。
                adoptedId = "s-${finals.size}"
            }
        }
        question = EditText(this).apply {
            hint = "想从素材中查证什么？"
            setText(savedInstanceState?.getString("question"))
            page.addView(this)
        }
        ask = button("按素材回答") { generate(GenerationKind.ANSWER) }
        write = button("写成一章") { generate(GenerationKind.CHAPTER) }
        cancel = button("取消生成") { cancelGeneration() }.apply { isEnabled = false }
        modelStatus = label("等待提交素材。")
        modelOutput = label("").apply { setTextIsSelectable(true) }

        baseUrlInput.setText(prefs.getString(KEY_BASE_URL, ""))
        apiKeyInput.setText(prefs.getString(KEY_API_KEY, ""))
        modelInput.setText(prefs.getString(KEY_MODEL, ""))
        modeSpinner.setSelection(StructuredMode.entries.indexOf(savedMode()).coerceAtLeast(0))
        refreshConfigStatus()

        connectivityManager = getSystemService(ConnectivityManager::class.java)
        // ACCESS_NETWORK_STATE 已在 debug manifest 声明（normal 级，安装即授予），正常走完整探测。
        // 保留缺权限时的防御性降级：跳过探测、按“网络可用”处理，由真实请求的错误分类兜底提示。
        networkStateKnown = checkSelfPermission(Manifest.permission.ACCESS_NETWORK_STATE) ==
            PackageManager.PERMISSION_GRANTED
        if (networkStateKnown) {
            networkAvailable = hasInternet()
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        } else {
            networkAvailable = true
        }
        applyAvailability()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                CaptureService.state.collect { state ->
                    start.isEnabled = !state.active
                    pause.isEnabled = state.active
                    microphoneStatus.text = buildString {
                        appendLine(state.status)
                        append("已采集 ${state.durationMs} ms · 当前积压 ${state.backlogMs} ms")
                        append(" · 峰值 ${state.peakBacklogMs} ms")
                        state.firstPartialMs?.let { append(" · 首字 ${it} ms") }
                        if (state.finals.isNotEmpty()) append("\n定稿\n${state.finals.joinToString("\n")}")
                        if (state.partial.isNotEmpty()) append("\n临时文字\n${state.partial}")
                    }
                }
            }
        }
    }

    private fun launchCapture() {
        try {
            startForegroundService(Intent(this, CaptureService::class.java))
        } catch (_: IllegalStateException) {
            microphoneStatus.text = "请回到此页面后重试。"
        } catch (_: SecurityException) {
            microphoneStatus.text = "请检查麦克风权限后重试。"
        }
    }

    private fun savedMode(): StructuredMode =
        runCatching { StructuredMode.valueOf(prefs.getString(KEY_STRUCTURED_MODE, "") ?: "") }
            .getOrDefault(StructuredMode.JSON_OBJECT)

    private fun readConfig(): ApiConfig? {
        val base = prefs.getString(KEY_BASE_URL, "")!!.trim()
        val key = prefs.getString(KEY_API_KEY, "")!!.trim()
        val model = prefs.getString(KEY_MODEL, "")!!.trim()
        if (base.isEmpty() || key.isEmpty() || model.isEmpty()) return null
        return ApiConfig(base, key, model, savedMode(), prefs.getInt(KEY_MAX_TOKENS, 4096))
    }

    private fun fieldConfig(): ApiConfig? {
        val base = baseUrlInput.text.toString().trim()
        val key = apiKeyInput.text.toString().trim()
        val model = modelInput.text.toString().trim()
        if (base.isEmpty() || key.isEmpty() || model.isEmpty()) return null
        val mode = StructuredMode.entries.getOrElse(modeSpinner.selectedItemPosition) { StructuredMode.JSON_OBJECT }
        return ApiConfig(base, key, model, mode, prefs.getInt(KEY_MAX_TOKENS, 4096))
    }

    private fun saveConfig() {
        prefs.edit()
            .putString(KEY_BASE_URL, baseUrlInput.text.toString().trim())
            .putString(KEY_API_KEY, apiKeyInput.text.toString().trim())
            .putString(KEY_MODEL, modelInput.text.toString().trim())
            .putString(KEY_STRUCTURED_MODE,
                StructuredMode.entries.getOrElse(modeSpinner.selectedItemPosition) { StructuredMode.JSON_OBJECT }.name)
            .putInt(KEY_MAX_TOKENS, prefs.getInt(KEY_MAX_TOKENS, 4096))
            .apply()
        refreshConfigStatus()
        // 保存成功后自动拉取一次模型列表（可取消，失败不阻断保存）。
        if (baseUrlInput.text.toString().trim().isNotEmpty() && apiKeyInput.text.toString().trim().isNotEmpty()) {
            fetchModels()
        }
    }

    private fun refreshConfigStatus() {
        val config = readConfig()
        configStatus.text = if (config == null) "未配置" else "已配置 · ${config.model}"
        applyAvailability()
    }

    private fun testConnection() {
        val config = fieldConfig()
        if (config == null) {
            configStatus.text = "未配置"
            return
        }
        testButton.isEnabled = false
        testButton.text = "测试中…"
        // 持有实例，便于取消/onDestroy 时调 cancel() 中断阻塞请求（同生成路径）。
        val call = ApiGeneration(config)
        testCall = call
        testJob = lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { call.testConnection() }
                configStatus.text = "端点与凭据可用"
            } catch (error: CancellationException) {
                configStatus.text = "连接测试已取消。"
            } catch (error: Exception) {
                configStatus.text = describe(error)
            } finally {
                testButton.text = "连接测试"
                // 先清引用再刷新：协程此刻仍是 Completing 态，isActive==true 会把按钮永久禁用。
                testCall = null
                testJob = null
                applyAvailability()
            }
        }
    }

    private fun cancelTest() {
        val call = testCall ?: return
        testCall = null
        testJob?.cancel()
        // disconnect 可能阻塞，放到独立线程，避免卡住主线程。
        Thread { call.cancel() }.start()
    }

    /** 拉取可用模型列表；只需 Base URL 与 Key，模型名可空。失败保留手填兜底。 */
    private fun fetchModels() {
        val base = baseUrlInput.text.toString().trim()
        val key = apiKeyInput.text.toString().trim()
        if (base.isEmpty() || key.isEmpty()) {
            configStatus.text = "请先填写 Base URL 与 API Key。"
            return
        }
        val config = ApiConfig(base, key, modelInput.text.toString().trim(),
            savedMode(), prefs.getInt(KEY_MAX_TOKENS, 4096))
        fetchModelsButton.isEnabled = false
        fetchModelsButton.text = "拉取中…"
        val call = ApiGeneration(config)
        modelsCall = call
        modelsJob = lifecycleScope.launch {
            try {
                val models = withContext(Dispatchers.IO) { call.listModels() }
                // 自动选中：当前模型名非空且在列表中则保持不变，否则选列表第一项。
                val current = modelInput.text.toString().trim()
                val chosen = if (current.isNotEmpty() && current in models) current else models.first()
                modelOptions.clear()
                modelOptions.addAll(models)
                modelSpinner.setSelection(models.indexOf(chosen))
                // 选中值同步写回输入框与 SharedPreferences（Spinner 回调因值相同而跳过）。
                modelInput.setText(chosen)
                prefs.edit().putString(KEY_MODEL, chosen).apply()
                refreshConfigStatus()
                configStatus.text = "已拉取 ${models.size} 个模型 · $chosen"
            } catch (error: CancellationException) {
                configStatus.text = "拉取模型已取消。"
            } catch (error: Exception) {
                // 失败不阻断保存：不清空已有配置，手填模型名仍可用。
                configStatus.text = describe(error)
            } finally {
                fetchModelsButton.text = "拉取模型"
                // 先清引用再刷新：协程此刻仍是 Completing 态，isActive==true 会把按钮永久禁用。
                modelsCall = null
                modelsJob = null
                applyAvailability()
            }
        }
    }

    private fun cancelModelsFetch() {
        val call = modelsCall ?: return
        modelsCall = null
        modelsJob?.cancel()
        // disconnect 可能阻塞，放到独立线程，避免卡住主线程。
        Thread { call.cancel() }.start()
    }

    private fun generate(kind: GenerationKind) {
        val material = source.text.toString().trim()
        val query = question.text.toString().trim()
        if (material.isEmpty() || (kind == GenerationKind.ANSWER && query.isEmpty())) {
            modelStatus.text = if (material.isEmpty()) "请先填写素材或采用定稿。" else "请输入问题。"
            return
        }
        val config = readConfig()
        if (config == null) {
            modelStatus.text = "请先保存生成 API 配置。"
            return
        }
        if (!networkAvailable) {
            modelStatus.text = "当前无网络，成章与问答不可用；录音与转写不受影响。"
            return
        }
        val id = if (material == adoptedText && adoptedId != null) adoptedId!!
            else "s-${SystemClock.elapsedRealtime()}"
        val call = ApiGeneration(config)
        request = call
        generationControls(true)
        modelStatus.text = "正在调用云端模型…"
        modelOutput.text = ""
        val begin = SystemClock.elapsedRealtime()
        // 首个非空增量到达的时间，用于 S2 基线里的「生成首字延迟」；0 表示尚未收到。
        val firstPartMs = AtomicLong(0)
        job = lifecycleScope.launch {
            try {
                val answer = withContext(Dispatchers.IO) {
                    call.run(kind, listOf(Source(id, material)), query) { part ->
                        if (part.isNotEmpty()) firstPartMs.compareAndSet(0, SystemClock.elapsedRealtime() - begin)
                        runOnUiThread { if (request === call) modelOutput.text = part }
                    }
                }
                modelOutput.text = answer
                val first = firstPartMs.get().takeIf { it > 0 }
                modelStatus.text = buildString {
                    append("已完成 · ${SystemClock.elapsedRealtime() - begin} ms")
                    if (first != null) append(" · 首字 $first ms")
                }
            } catch (error: CancellationException) {
                modelStatus.text = "已取消。"
            } catch (error: Exception) {
                modelStatus.text = describe(error)
                modelOutput.text = ""
            } finally {
                if (request === call) {
                    request = null
                    generationControls(false)
                }
            }
        }
    }

    /** ApiGeneration 已把多数错误翻译成中文 IOException；这里补充分类兜底。 */
    private fun describe(error: Exception): String = when (error) {
        is java.net.UnknownHostException -> "无网络或域名解析失败，请检查端点地址。"
        is javax.net.ssl.SSLException -> "证书或 TLS 问题，请检查端点证书。"
        is java.net.SocketTimeoutException -> "请求超时，请重试。"
        is IllegalArgumentException -> "配置或素材不合法：${error.message ?: "请检查输入。"}"
        is IOException -> error.message ?: "网络请求失败，请重试。"
        else -> error.localizedMessage ?: "云端调用中断，请重试。"
    }

    private fun hasInternet(): Boolean {
        val manager = connectivityManager ?: return false
        return try {
            val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: SecurityException) {
            false
        }
    }

    private fun applyAvailability() {
        val ready = readConfig() != null && networkAvailable && !generationBusy
        ask.isEnabled = ready
        write.isEnabled = ready
        testButton.isEnabled = fieldConfig() != null && networkAvailable &&
            !generationBusy && testJob?.isActive != true
        fetchModelsButton.isEnabled = baseUrlInput.text.toString().trim().isNotEmpty() &&
            apiKeyInput.text.toString().trim().isNotEmpty() && networkAvailable && modelsJob?.isActive != true
        modelSpinner.isEnabled = modelOptions.count > 0
        cancel.isEnabled = generationBusy
        networkStatus.text = when {
            !networkStateKnown -> "网络状态未知（缺少 ACCESS_NETWORK_STATE 权限），以请求结果为准。"
            networkAvailable -> "网络可用。"
            else -> "当前无网络，成章与问答不可用；录音与转写不受影响。"
        }
    }

    private fun generationControls(busy: Boolean) {
        generationBusy = busy
        applyAvailability()
    }

    private fun cancelGeneration() {
        val call = request ?: return
        request = null
        generationBusy = false
        job?.cancel()
        // disconnect 可能阻塞，放到独立线程，避免卡住主线程。
        Thread { call.cancel() }.start()
        modelOutput.text = ""
        modelStatus.text = "已取消。"
        generationControls(false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("source", source.text.toString())
        outState.putString("question", question.text.toString())
    }

    override fun onDestroy() {
        cancelGeneration()
        cancelTest()
        cancelModelsFetch()
        try {
            if (networkStateKnown) connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: IllegalArgumentException) {
            // callback was never registered
        }
        super.onDestroy()
    }

    private fun input(hintText: String, password: Boolean = false) = EditText(this).apply {
        hint = hintText
        setSingleLine()
        if (password) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        page.addView(this)
    }

    private fun button(title: String, clicked: () -> Unit) = Button(this).apply {
        text = title
        setOnClickListener { clicked() }
        page.addView(this)
    }

    private fun label(value: String, size: Float = 16f) = TextView(this).apply {
        text = value
        textSize = size
        page.addView(this)
    }

    private companion object {
        const val PREFS_NAME = "probe-api"
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_KEY = "api_key"
        const val KEY_MODEL = "model"
        const val KEY_STRUCTURED_MODE = "structured_mode"
        const val KEY_MAX_TOKENS = "max_tokens"
    }
}