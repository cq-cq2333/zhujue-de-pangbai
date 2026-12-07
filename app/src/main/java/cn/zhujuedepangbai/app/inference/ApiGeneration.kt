package cn.zhujuedepangbai.app.inference

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.CancellationException
import javax.net.ssl.SSLException

/** Generation task kinds and the JSON fields each one must produce. */
enum class GenerationKind(val fields: List<String>) {
    ANSWER(listOf("answer")),
    CHAPTER(listOf("title", "excerpt", "body")),
}

/** How strictly the cloud endpoint is asked to enforce JSON output. */
enum class StructuredMode { JSON_SCHEMA, JSON_OBJECT, OFF }

/** Caller-supplied endpoint configuration; keeps this class free of Android APIs. */
data class ApiConfig(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val structuredMode: StructuredMode = StructuredMode.JSON_OBJECT,
    // 长素材事件的正文易超 2048 被截断（finish_reason=length），提高到 4096
    val maxTokens: Int = 4096,
)

/** One citation source handed to the model. */
data class Source(val id: String, val text: String)

/** 结构化生成结果：字段值与模型引用的来源 id，供队列直接落库。 */
data class GenerationOutput(val fields: Map<String, String>, val sourceIds: List<String>)

/**
 * One streaming request to an OpenAI-compatible cloud endpoint.
 *
 * No Android framework APIs are referenced so this runs in plain JVM unit tests.
 * Logging discipline: never log the API key, source text, or model output.
 */
class ApiGeneration(private val config: ApiConfig) {
    @Volatile private var cancelled = false
    @Volatile private var connection: HttpURLConnection? = null

    fun cancel() {
        cancelled = true
        connection?.disconnect()
    }

    /** Blocking streaming generation; [update] receives the accumulated full text. */
    fun run(kind: GenerationKind, sources: List<Source>, question: String, update: (String) -> Unit): String {
        val output = generate(kind, sources, question, update)
        return (kind.fields.map { output.fields.getValue(it) } + "取材自 ${output.sourceIds.joinToString("、")}")
            .joinToString("\n\n")
    }

    /** 与 run 相同的流式请求，但返回结构化字段，供章节队列直接落库。 */
    fun generate(
        kind: GenerationKind,
        sources: List<Source>,
        question: String,
        update: (String) -> Unit,
        styleHint: String = "",
    ): GenerationOutput {
        validateConfig()
        require(sources.isNotEmpty()) { "素材不能为空。" }
        require(sources.all { it.id.isNotBlank() && it.text.isNotBlank() }) { "素材编号与原文不能为空。" }
        require(sources.map { it.id }.distinct().size == sources.size) { "素材编号不能重复。" }
        require(kind != GenerationKind.ANSWER || question.isNotBlank())
        val ids = sources.map { it.id }
        var mode = config.structuredMode
        while (true) {
            checkActive()
            var http: HttpURLConnection? = null
            try {
                // open()  inside try so connect/write failures are translated by translateNetwork too.
                http = open(chatUrl(), request(kind, sources, question, ids, mode, styleHint))
                val code = http.responseCode
                val errorText = if (code == 200) "" else errorBody(http)
                if (code == 400 && mode != StructuredMode.OFF && errorText.contains("response_format")) {
                    // Some vendors reject response_format; downgrade one level per retry,
                    // bounded chain JSON_SCHEMA -> JSON_OBJECT -> OFF (at most two retries).
                    mode = if (mode == StructuredMode.JSON_SCHEMA) StructuredMode.JSON_OBJECT else StructuredMode.OFF
                    continue
                }
                if (code != 200) throw classifyHttp(code, errorText)
                return readStream(kind, ids, http, update)
            } catch (e: IOException) {
                throw translateNetwork(e)
            } finally {
                http?.disconnect()
                connection = null
            }
        }
    }

    /** Minimal non-streaming probe: only checks reachability and auth, never exposes model text. */
    fun testConnection() {
        validateConfig()
        checkActive()
        var http: HttpURLConnection? = null
        try {
            http = open(chatUrl(), pingRequest())
            val code = http.responseCode
            if (code != 200) throw classifyHttp(code, errorBody(http))
            // 排空响应体。不要用 OutputStream.nullOutputStream()/InputStream.transferTo()：
            // 它们是 Java 11 API，Android 上直到 API 33 才提供，minSdk 26/API 29 设备会 NoSuchMethodError。
            http.inputStream.use { input ->
                val buffer = ByteArray(1024)
                while (input.read(buffer) != -1) {
                    // 连接测试只验可达与鉴权，丢弃响应正文。
                }
            }
        } catch (e: IOException) {
            throw translateNetwork(e)
        } finally {
            http?.disconnect()
            connection = null
        }
    }

    /**
     * 阻塞式拉取可用模型列表（GET /models），供后台线程调用；沿用 cancel() 取消机制。
     * 模型名可为空：拉取列表正是为了免去手填。日志与异常文案绝不含 API Key。
     */
    fun listModels(): List<String> {
        if (config.baseUrl.isBlank() || config.apiKey.isBlank()) {
            throw IOException("请先配置 API 端点与 Key。")
        }
        checkActive()
        var http: HttpURLConnection? = null
        try {
            http = openGet(modelsUrl())
            val code = http.responseCode
            if (code == 404) throw ModelsMessageException(MODELS_UNAVAILABLE)
            // 防御性脱敏：个别厂商会在错误体里回显凭据，透出前先把 Key 替换掉。
            if (code != 200) {
                throw ModelsMessageException(classifyHttp(code, scrubKey(errorBody(http))).message ?: "云端返回 HTTP $code。")
            }
            val text = http.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
            checkActive()
            val root = try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw ModelsMessageException("模型列表响应不是有效 JSON，无法解析。")
            }
            val data = root.optJSONArray("data")
            if (data == null || data.length() == 0) throw ModelsMessageException(MODELS_UNAVAILABLE)
            // 保持服务端顺序、去重；忽略缺失或非字符串 id 的项。
            val models = LinkedHashSet<String>()
            for (i in 0 until data.length()) {
                val id = data.optJSONObject(i)?.opt("id")
                if (id is String && id.isNotBlank()) models.add(id)
            }
            if (models.isEmpty()) throw ModelsMessageException(MODELS_UNAVAILABLE)
            return models.toList()
        } catch (e: IOException) {
            // 语义错误文案已定稿，直接透出；真正的网络故障加统一前缀，后半段沿用具体原因。
            if (e is ModelsMessageException) throw e
            throw IOException("无法获取模型列表（网络不可达、超时或连接被拒绝）：${translateNetwork(e).message ?: "请重试。"}")
        } finally {
            http?.disconnect()
            connection = null
        }
    }

    private fun validateConfig() {
        if (config.baseUrl.isBlank() || config.apiKey.isBlank() || config.model.isBlank()) {
            throw IOException("请先配置 API 端点、Key 与模型。")
        }
    }

    private fun checkActive() {
        if (cancelled) throw CancellationException()
    }

    private fun openGet(url: URL): HttpURLConnection {
        val http = url.openConnection() as HttpURLConnection
        connection = http
        http.requestMethod = "GET"
        http.connectTimeout = 10_000
        http.readTimeout = 120_000
        http.instanceFollowRedirects = false
        http.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
        http.setRequestProperty("Accept", "application/json")
        return http
    }

    private fun open(url: URL, body: JSONObject): HttpURLConnection {
        val http = url.openConnection() as HttpURLConnection
        connection = http
        http.requestMethod = "POST"
        http.connectTimeout = 10_000
        http.readTimeout = 120_000
        http.instanceFollowRedirects = false
        http.doOutput = true
        http.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
        http.setRequestProperty("Content-Type", "application/json")
        http.setRequestProperty("Accept", "text/event-stream")
        http.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        return http
    }

    private fun readStream(
        kind: GenerationKind,
        ids: List<String>,
        http: HttpURLConnection,
        update: (String) -> Unit,
    ): GenerationOutput {
        val output = StringBuilder()
        var finishReason = ""
        var done = false
        http.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            while (true) {
                checkActive()
                val line = reader.readLine() ?: break
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                // Standard SSE: one event per physical line. Never split on a bare "data:"
                // substring — model content may legitimately contain that literal text.
                // 先去除行首尾空白再判断前缀，与脚本侧宽容度对齐（口径 7）。
                if (!trimmed.startsWith("data:")) continue
                val data = trimmed.substring(5).trim()
                if (data.isEmpty()) continue
                // 收到 [DONE] 即置 done 标志并结束读取；终止判定交给下方统一口径（口径 1）。
                if (data == "[DONE]") { done = true; break }
                val choice = try {
                    JSONObject(data).optJSONArray("choices")?.optJSONObject(0)
                } catch (e: JSONException) { null } ?: continue
                val delta = choice.optJSONObject("delta")
                if (delta != null && !delta.isNull("content")) {
                    output.append(delta.getString("content"))
                    update(output.toString())
                }
                if (!choice.isNull("finish_reason")) finishReason = choice.getString("finish_reason")
            }
        }
        checkActive()
        // 统一流终止判定（与 scripts/s2_api.py 完全一致）：
        // length 仅当结构化字段完整时接受，否则截断；来源校验失败属结果无效而非截断（口径 3/6）。
        if (finishReason == "length") {
            try {
                return parseResult(kind, ids, output.toString())
            } catch (e: InvalidSourcesException) {
                throw e
            } catch (e: IOException) {
                throw IOException("输出被截断，请重试或调高上限。")
            }
        }
        // 未收到 [DONE] 时才依据 finish_reason 判定中断或服务端终止（口径 2/4/5）。
        if (!done) {
            if (finishReason.isEmpty()) throw IOException("生成中断，请重试。")
            if (finishReason != "stop") {
                throw IOException("服务端终止了生成（finish_reason=$finishReason），请重试。")
            }
        }
        // 接受终止后仍照常执行解析与字段/来源校验（口径 8）；失败属结果无效（口径 6）。
        return parseResult(kind, ids, output.toString())
    }

    private fun parseResult(kind: GenerationKind, ids: List<String>, raw: String): GenerationOutput {
        val result = extractJsonObject(raw)
        val fields = kind.fields.associateWith { result.optString(it).trim() }
        if (fields.values.any { it.isEmpty() }) throw IOException("生成结果无效：缺少必需字段。")
        val sources = result.optJSONArray("sources")
        if (sources == null || sources.length() == 0) throw InvalidSourcesException()
        val cited = ArrayList<String>()
        for (i in 0 until sources.length()) {
            val id = sources.optString(i)
            if (id !in ids || id in cited) throw InvalidSourcesException()
            cited.add(id)
        }
        return GenerationOutput(fields, cited)
    }

    /** 来源校验失败：与 finish_reason 无关，永远属于「生成结果无效」，不得归为截断（口径 6）。 */
    private class InvalidSourcesException : IOException("生成结果无效：来源校验未通过。")

    private fun extractJsonObject(raw: String): JSONObject {
        var text = raw.trim()
        val fence = Regex("```(?:json)?\\s*([\\s\\S]*?)```").find(text)
        if (fence != null) text = fence.groupValues[1].trim()
        val start = text.indexOf('{')
        if (start < 0) throw IOException("生成结果无效：未能解析出完整 JSON。")
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        return try {
                            JSONObject(text.substring(start, i + 1))
                        } catch (e: JSONException) {
                            throw IOException("生成结果无效：未能解析出完整 JSON。")
                        }
                    }
                }
            }
        }
        throw IOException("生成结果无效：未能解析出完整 JSON。")
    }

    // internal（而非 private）：供 JVM 单测直接断言规范化结果，避免测试触碰真实网络。
    internal fun chatUrl(): URL {
        val url = URL(config.baseUrl.trim())
        val path = url.path.trimEnd('/')
        val endpoint = when {
            // Already a full endpoint: use as is, never append a version segment.
            path.endsWith("/chat/completions") -> path
            // Bare host (with optional port): default to the OpenAI-style /v1 prefix.
            path.isEmpty() -> "/v1/chat/completions"
            // Path already carries a version or vendor prefix (/v1, /api/paas/v4,
            // /compatible-mode/v1, ...): only append the endpoint, never /v1.
            else -> "$path/chat/completions"
        }
        val query = url.query?.let { "?$it" } ?: ""
        return URL("${url.protocol}://${url.authority}$endpoint$query")
    }

    // internal：供 JVM 单测直接断言派生结果。规则：先按 chatUrl() 四分支得到 chat 端点，
    // 再把 path 末尾的 /chat/completions 换成 /models，query 原样保留在末尾，绝不额外追加 /v1。
    internal fun modelsUrl(): URL {
        val chat = chatUrl()
        val path = chat.path.removeSuffix("/chat/completions") + "/models"
        val query = chat.query?.let { "?$it" } ?: ""
        return URL("${chat.protocol}://${chat.authority}$path$query")
    }

    private fun request(
        kind: GenerationKind,
        sources: List<Source>,
        question: String,
        ids: List<String>,
        mode: StructuredMode,
        styleHint: String,
    ): JSONObject {
        val task = when (kind) {
            GenerationKind.ANSWER -> "仅凭素材回答提问，缺少依据时说明未知。"
            GenerationKind.CHAPTER -> "根据素材写一篇简短的第一人称中文小说。title 是短标题，excerpt 是首页片段，body 是正文。正文分成 3 至 5 个自然段，段落之间用 \\n\\n 分隔。"
        }
        val limits = mapOf("answer" to 300, "title" to 24, "excerpt" to 80, "body" to 800)
        val fieldSpec = kind.fields.joinToString("、") { "$it（字符串，1 至 ${limits.getValue(it)} 字）" }
        // Embed the JSON contract in the prompt because some vendors ignore response_format.
        val contract = "只输出一个 JSON 对象，不要使用 Markdown 代码围栏，不要输出任何解释文字。" +
            "必须包含字段：$fieldSpec、sources（字符串数组，至少 1 项，不得重复，" +
            "每一项只能取自输入素材的 id：${ids.joinToString("、")}）。使用简体中文。"
        val input = JSONObject().put("sources", JSONArray().apply {
            for (s in sources) put(JSONObject().put("id", s.id).put("原文", s.text))
        })
        if (kind == GenerationKind.ANSWER) input.put("问题", question)
        val messages = JSONArray()
            .put(
                JSONObject().put("role", "system").put(
                    "content",
                    if (styleHint.isBlank()) "$task $contract" else "$task $styleHint $contract",
                ),
            )
            .put(JSONObject().put("role", "user").put("content", input.toString()))
        val body = JSONObject().put("model", config.model).put("messages", messages)
            .put("stream", true).put("temperature", 0.2).put("max_tokens", config.maxTokens)
        when (mode) {
            StructuredMode.JSON_SCHEMA -> {
                val properties = JSONObject()
                for (field in kind.fields) {
                    properties.put(field, JSONObject().put("type", "string").put("minLength", 1)
                        .put("maxLength", limits.getValue(field)))
                }
                properties.put("sources", JSONObject().put("type", "array").put("minItems", 1)
                    .put("items", JSONObject().put("type", "string").put("enum", JSONArray(ids))))
                val schema = JSONObject().put("type", "object").put("properties", properties)
                    .put("required", JSONArray(kind.fields + "sources")).put("additionalProperties", false)
                body.put("response_format", JSONObject().put("type", "json_schema").put("json_schema",
                    JSONObject().put("name", "result").put("schema", schema)))
            }
            StructuredMode.JSON_OBJECT ->
                body.put("response_format", JSONObject().put("type", "json_object"))
            StructuredMode.OFF -> Unit
        }
        return body
    }

    private fun pingRequest(): JSONObject = JSONObject()
        .put("model", config.model)
        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
        .put("stream", false)
        .put("max_tokens", 1)

    private fun classifyHttp(code: Int, body: String): IOException = when (code) {
        401, 403 -> IOException("API Key 无效或无权限（HTTP $code）。")
        429 -> IOException("请求被限流，请稍后重试（HTTP 429）。")
        else -> IOException("云端返回 HTTP $code。${body.take(200)}")
    }

    private fun errorBody(http: HttpURLConnection): String = try {
        http.errorStream?.use { String(it.readBytes().take(4096).toByteArray(), Charsets.UTF_8) } ?: ""
    } catch (e: IOException) { "" }

    private fun translateNetwork(e: IOException): IOException = when (e) {
        is UnknownHostException -> IOException("无网络或域名解析失败，请检查端点地址。")
        is SSLException -> IOException("证书或 TLS 握手失败，请检查端点证书。")
        is SocketTimeoutException -> IOException("请求超时，请重试。")
        else -> e
    }

    private fun scrubKey(body: String): String =
        if (config.apiKey.isBlank()) body else body.replace(config.apiKey, "***")

    /** 模型列表语义错误：文案已定稿，不得再被网络错误前缀包裹。 */
    private class ModelsMessageException(message: String) : IOException(message)

    private companion object {
        const val MODELS_UNAVAILABLE = "该端点未提供可用模型列表，请手动填写模型名。"
    }
}