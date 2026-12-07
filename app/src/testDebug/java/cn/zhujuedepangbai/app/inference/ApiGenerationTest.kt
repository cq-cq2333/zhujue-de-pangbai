package cn.zhujuedepangbai.app.inference

import java.io.DataInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CancellationException
import java.util.concurrent.CopyOnWriteArrayList
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Offline JVM tests for [ApiGeneration] backed by a hand-rolled HTTP/SSE stub.
 * The stub uses only java.base (ServerSocket/Socket), so it compiles against the
 * mockable android.jar used for unit tests without any extra dependency.
 */
class ApiGenerationTest {
    private data class Captured(
        val method: String,
        val path: String,
        val query: String?,
        val authorization: String?,
        val accept: String?,
        val body: String,
    )

    private var stub: StubServer? = null

    @After
    fun tearDown() {
        stub?.close()
        stub = null
    }

    private fun withServer(
        handler: (StubResponse, List<Captured>) -> Unit,
        block: (String, List<Captured>) -> Unit,
    ) {
        val captured = CopyOnWriteArrayList<Captured>()
        val server = StubServer(handler, captured)
        stub = server
        try {
            block("http://127.0.0.1:${server.port}", captured)
        } finally {
            server.close()
        }
    }

    private fun sse(response: StubResponse, body: String) {
        response.write(200, "text/event-stream", body)
    }

    private fun httpError(response: StubResponse, code: Int, body: String) {
        response.write(code, "application/json", body)
    }

    private fun delta(content: String): String =
        "data: " + JSONObject().put("choices", org.json.JSONArray().put(
            JSONObject().put("delta", JSONObject().put("content", content)))) + "\n\n"

    private fun finish(reason: String): String =
        "data: " + JSONObject().put("choices", org.json.JSONArray().put(
            JSONObject().put("delta", JSONObject()).put("finish_reason", reason))) + "\n\n"

    private fun resultJson(answer: String = "回答", sources: List<String> = listOf("src-001")): String =
        JSONObject().put("answer", answer).put("sources", org.json.JSONArray(sources)).toString()

    private fun config(base: String, mode: StructuredMode = StructuredMode.JSON_OBJECT) =
        ApiConfig(base, "test-key", "test-model", mode)

    private fun sources() = listOf(Source("src-001", "素材一"), Source("src-002", "素材二"))

    private fun expectIOException(messagePart: String, block: () -> Unit) {
        try {
            block()
            fail("Expected IOException containing: $messagePart")
        } catch (e: IOException) {
            assertTrue("Unexpected message: ${e.message}", e.message?.contains(messagePart) == true)
        }
    }

    /** 口径 6：与 finish_reason 无关的解析/校验失败必须报「生成结果无效」，绝不能误报为截断。 */
    private fun expectInvalidResultNotTruncation(block: () -> Unit) {
        try {
            block()
            fail("Expected IOException reporting invalid result")
        } catch (e: IOException) {
            val msg = e.message ?: ""
            assertTrue("Expected 生成结果无效, got: $msg", msg.contains("生成结果无效"))
            assertFalse("Must not report truncation: $msg", msg.contains("输出被截断"))
        }
    }

    @Test
    fun streamingUpdatesAccumulateFullTextAndDoneTerminatesTheStream() {
        val json = resultJson()
        val part1 = json.substring(0, json.length / 2)
        val part2 = json.substring(json.length / 2)
        withServer({ response, _ ->
            sse(response, delta(part1) + delta(part2) + finish("stop") + "data: [DONE]\n\n")
        }) { base, captured ->
            val updates = ArrayList<String>()
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") { updates.add(it) }
            assertEquals(listOf(part1, part1 + part2), updates)
            assertEquals("回答\n\n取材自 src-001", result)
            assertEquals(1, captured.size)
            assertEquals("/v1/chat/completions", captured[0].path)
            assertEquals("Bearer test-key", captured[0].authorization)
            val body = JSONObject(captured[0].body)
            assertEquals("test-model", body.getString("model"))
            assertTrue(body.getBoolean("stream"))
            assertEquals(4096, body.getInt("max_tokens"))
            assertEquals("json_object", body.getJSONObject("response_format").getString("type"))
            val input = JSONObject(body.getJSONArray("messages").getJSONObject(1).getString("content"))
            assertEquals(2, input.getJSONArray("sources").length())
            assertEquals("src-001", input.getJSONArray("sources").getJSONObject(0).getString("id"))
            assertFalse(captured[0].body.contains("\"s1\""))
        }
    }

    @Test
    fun lengthFinishWithCompleteFieldsIsAccepted() {
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + finish("length") + "data: [DONE]\n\n")
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun lengthFinishWithTruncatedFieldsReportsTruncation() {
        withServer({ response, _ ->
            sse(response, delta("{\"answer\":\"半截") + finish("length") + "data: [DONE]\n\n")
        }) { base, _ ->
            expectIOException("输出被截断") {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun missingFieldReportsMissingContent() {
        val json = JSONObject().put("sources", org.json.JSONArray(listOf("src-001"))).toString()
        withServer({ response, _ ->
            sse(response, delta(json) + finish("stop") + "data: [DONE]\n\n")
        }) { base, _ ->
            expectIOException("生成结果无效") {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun codeFenceAndSurroundingNoiseAreToleratedByTheParser() {
        val noisy = "好的，以下是结果：\n```json\n" + resultJson() + "\n```\n希望对你有帮助。"
        withServer({ response, _ ->
            sse(response, delta(noisy) + finish("stop") + "data: [DONE]\n\n")
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun sourcesMustBeANonEmptySubsetOfTheInputIds() {
        val cases = listOf(
            listOf("src-002") to true,
            listOf("src-001", "src-002") to true,
            listOf("src-999") to false,
            emptyList<String>() to false,
            listOf("src-001", "src-001") to false,
        )
        for ((cited, ok) in cases) {
            withServer({ response, _ ->
                sse(response, delta(resultJson(sources = cited)) + finish("stop") + "data: [DONE]\n\n")
            }) { base, _ ->
                if (ok) {
                    val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
                    assertEquals("回答\n\n取材自 ${cited.joinToString("、")}", result)
                } else {
                    expectIOException("生成结果无效") {
                        ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
                    }
                }
            }
        }
    }

    @Test
    fun unauthorizedAndForbiddenResponsesReportInvalidKey() {
        for (code in listOf(401, 403)) {
            withServer({ response, _ -> httpError(response, code, "{\"error\":\"unauthorized\"}") }) { base, _ ->
                expectIOException("API Key 无效或无权限") {
                    ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
                }
            }
        }
    }

    @Test
    fun rateLimitedResponseReportsThrottling() {
        withServer({ response, _ -> httpError(response, 429, "{\"error\":\"rate limit\"}") }) { base, _ ->
            expectIOException("限流") {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun otherNonOkResponsesCarryTheStatusCode() {
        withServer({ response, _ -> httpError(response, 500, "boom") }) { base, _ ->
            expectIOException("HTTP 500") {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun streamCutBeforeDoneReportsInterruption() {
        withServer({ response, _ ->
            // Half a response, then close without [DONE] or finish_reason.
            response.write(200, "text/event-stream", delta("{\"answer\":\"半"))
        }) { base, _ ->
            expectIOException("生成中断") {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun cancelThrowsCancellationException() {
        withServer({ response, _ ->
            sse(response, delta("a") + delta("b") + finish("stop") + "data: [DONE]\n\n")
        }) { base, _ ->
            val generation = ApiGeneration(config(base))
            try {
                generation.run(GenerationKind.ANSWER, sources(), "问题") { generation.cancel() }
                fail("Expected CancellationException")
            } catch (expected: CancellationException) {
                // expected
            }
        }
    }

    @Test
    fun badRequestMentioningResponseFormatDowngradesOnceAndSucceeds() {
        withServer({ response, captured ->
            if (captured.size == 1) {
                httpError(response, 400, "{\"error\":\"response_format is not supported\"}")
            } else {
                sse(response, delta(resultJson()) + finish("stop") + "data: [DONE]\n\n")
            }
        }) { base, captured ->
            val result = ApiGeneration(config(base, StructuredMode.JSON_SCHEMA))
                .run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
            assertEquals(2, captured.size)
            assertEquals("json_schema", JSONObject(captured[0].body).getJSONObject("response_format").getString("type"))
            assertEquals("json_object", JSONObject(captured[1].body).getJSONObject("response_format").getString("type"))
        }
    }

    @Test
    fun badRequestWithoutResponseFormatMentionIsNotRetried() {
        withServer({ response, _ ->
            httpError(response, 400, "{\"error\":{\"message\":\"model not found: bad-model\"}}")
        }) { base, captured ->
            try {
                ApiGeneration(config(base, StructuredMode.JSON_SCHEMA)).run(GenerationKind.ANSWER, sources(), "问题") {}
                fail("Expected IOException")
            } catch (e: IOException) {
                assertTrue("Unexpected message: ${e.message}", e.message?.contains("HTTP 400") == true)
                // 厂商错误体片段必须随错误消息透出，不能因 errorStream 被提前消费而丢失。
                assertTrue("Vendor error body lost: ${e.message}", e.message?.contains("model not found: bad-model") == true)
            }
            assertEquals(1, captured.size)
        }
    }

    @Test
    fun baseUrlVariantsAllNormalizeToTheChatCompletionsPath() {
        val suffixes = listOf("", "/", "/v1", "/v1/", "/v1/chat/completions", "/v1/chat/completions/")
        for (suffix in suffixes) {
            withServer({ response, _ ->
                sse(response, delta(resultJson()) + finish("stop") + "data: [DONE]\n\n")
            }) { base, captured ->
                val result = ApiGeneration(config(base + suffix)).run(GenerationKind.ANSWER, sources(), "问题") {}
                assertEquals("回答\n\n取材自 src-001", result)
                assertEquals("suffix=$suffix", "/v1/chat/completions", captured[0].path)
            }
        }
    }

    @Test
    fun blankConfigurationIsRejectedWithAClearMessage() {
        val valid = ApiConfig("http://127.0.0.1:1", "key", "model")
        val invalid = listOf(
            valid.copy(baseUrl = " "),
            valid.copy(apiKey = ""),
            valid.copy(model = ""),
        )
        for (cfg in invalid) {
            expectIOException("请先配置") {
                ApiGeneration(cfg).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
            expectIOException("请先配置") { ApiGeneration(cfg).testConnection() }
        }
    }

    @Test
    fun commentHeartbeatAndBlankLinesAreIgnored() {
        val json = resultJson()
        val part1 = json.substring(0, json.length / 2)
        val part2 = json.substring(json.length / 2)
        val stream = ": heartbeat\n\n" + delta(part1) + "\n: keep-alive\n" + delta(part2) +
            finish("stop") + "data: [DONE]\n\n"
        withServer({ response, _ -> sse(response, stream) }) { base, _ ->
            val updates = ArrayList<String>()
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") { updates.add(it) }
            assertEquals(2, updates.size)
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun literalDataTextInsideContentIsPreservedVerbatim() {
        // Regression: a bare split("data:") used to corrupt content containing the literal
        // text "data:" or "data: [DONE]". Standard SSE treats each physical line as one event.
        val tricky = "前缀 data: 中段 data: [DONE] 尾部 \"引号\" 与 {花括号}"
        val json = resultJson(answer = tricky)
        withServer({ response, _ ->
            sse(response, delta(json) + finish("stop").replaceFirst("data: ", "data:") + "data: [DONE]\n\n")
        }) { base, _ ->
            val updates = ArrayList<String>()
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") { updates.add(it) }
            assertEquals(listOf(json), updates)
            assertEquals("$tricky\n\n取材自 src-001", result)
            assertTrue(result.contains("data: [DONE]"))
        }
    }

    @Test
    fun jsonSchemaModeEmbedsActualSourceIdsInTheEnum() {
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + finish("stop") + "data: [DONE]\n\n")
        }) { base, captured ->
            ApiGeneration(config(base, StructuredMode.JSON_SCHEMA)).run(GenerationKind.ANSWER, sources(), "问题") {}
            val body = JSONObject(captured[0].body)
            val schema = body.getJSONObject("response_format").getJSONObject("json_schema").getJSONObject("schema")
            val enum = schema.getJSONObject("properties").getJSONObject("sources").getJSONObject("items").getJSONArray("enum")
            assertEquals(listOf("src-001", "src-002"), (0 until enum.length()).map { enum.getString(it) })
            assertEquals(300, schema.getJSONObject("properties").getJSONObject("answer").getInt("maxLength"))
            val system = body.getJSONArray("messages").getJSONObject(0).getString("content")
            assertTrue(system.contains("sources"))
            assertTrue(system.contains("src-001"))
        }
    }

    @Test
    fun offModeOmitsResponseFormatButKeepsThePromptContract() {
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + finish("stop") + "data: [DONE]\n\n")
        }) { base, captured ->
            ApiGeneration(config(base, StructuredMode.OFF)).run(GenerationKind.ANSWER, sources(), "问题") {}
            val body = JSONObject(captured[0].body)
            assertFalse(body.has("response_format"))
            assertTrue(body.getJSONArray("messages").getJSONObject(0).getString("content").contains("JSON"))
        }
    }

    @Test
    fun testConnectionSendsTinyNonStreamingRequestAndChecksAuth() {
        withServer({ response, _ ->
            response.write(200, "application/json", JSONObject().put("choices", org.json.JSONArray()).toString())
        }) { base, captured ->
            ApiGeneration(config(base)).testConnection()
            assertEquals(1, captured.size)
            assertEquals("/v1/chat/completions", captured[0].path)
            val body = JSONObject(captured[0].body)
            assertFalse(body.getBoolean("stream"))
            assertEquals(1, body.getInt("max_tokens"))
        }
        withServer({ response, _ -> httpError(response, 401, "{}") }) { base, _ ->
            expectIOException("API Key 无效或无权限") { ApiGeneration(config(base)).testConnection() }
        }
    }

    @Test
    fun chapterKindReturnsAllFieldsJoinedWithBlankLines() {
        val json = JSONObject().put("title", "标题").put("excerpt", "片段").put("body", "正文")
            .put("sources", org.json.JSONArray(listOf("src-002"))).toString()
        withServer({ response, _ ->
            sse(response, delta(json) + finish("stop") + "data: [DONE]\n\n")
        }) { base, captured ->
            val result = ApiGeneration(config(base)).run(GenerationKind.CHAPTER, sources(), "") {}
            assertEquals("标题\n\n片段\n\n正文\n\n取材自 src-002", result)
            val schemaBody = JSONObject(captured[0].body)
            assertEquals("test-model", schemaBody.getString("model"))
        }
    }

    @Test
    fun baseUrlNormalizationCoversVendorPrefixesPortsAndQuery() {
        val cases = listOf(
            "https://api.deepseek.com" to "https://api.deepseek.com/v1/chat/completions",
            "https://api.deepseek.com/" to "https://api.deepseek.com/v1/chat/completions",
            "https://api.deepseek.com/v1" to "https://api.deepseek.com/v1/chat/completions",
            "https://api.deepseek.com/v1/" to "https://api.deepseek.com/v1/chat/completions",
            "https://api.deepseek.com/v1/chat/completions" to "https://api.deepseek.com/v1/chat/completions",
            "https://open.bigmodel.cn/api/paas/v4" to "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            "https://open.bigmodel.cn/api/paas/v4/chat/completions" to "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            "https://dashscope.aliyuncs.com/compatible-mode/v1" to "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
            "https://api.moonshot.cn/v1" to "https://api.moonshot.cn/v1/chat/completions",
            "http://192.168.1.10:11434/v1" to "http://192.168.1.10:11434/v1/chat/completions",
            "http://192.168.1.10:11434" to "http://192.168.1.10:11434/v1/chat/completions",
            "https://x.com/v1?api-version=2024-01" to "https://x.com/v1/chat/completions?api-version=2024-01",
        )
        for ((input, expected) in cases) {
            // 直接断言纯函数规范化结果，完全离线，不发起任何连接（避免系统代理干扰）。
            assertEquals("input=$input", expected, ApiGeneration(config(input)).chatUrl().toString())
        }
    }

    @Test
    fun fullDowngradeChainSchemaToObjectToOffSucceeds() {
        withServer({ response, captured ->
            if (captured.size <= 2) {
                httpError(response, 400, "{\"error\":\"response_format is not supported\"}")
            } else {
                sse(response, delta(resultJson()) + finish("stop") + "data: [DONE]\n\n")
            }
        }) { base, captured ->
            val result = ApiGeneration(config(base, StructuredMode.JSON_SCHEMA))
                .run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
            assertEquals(3, captured.size)
            assertEquals("json_schema", JSONObject(captured[0].body).getJSONObject("response_format").getString("type"))
            assertEquals("json_object", JSONObject(captured[1].body).getJSONObject("response_format").getString("type"))
            assertFalse(JSONObject(captured[2].body).has("response_format"))
        }
    }

    @Test
    fun objectModeDowngradesToOffAndSucceeds() {
        withServer({ response, captured ->
            if (captured.size == 1) {
                httpError(response, 400, "{\"error\":\"response_format is not supported\"}")
            } else {
                sse(response, delta(resultJson()) + finish("stop") + "data: [DONE]\n\n")
            }
        }) { base, captured ->
            val result = ApiGeneration(config(base, StructuredMode.JSON_OBJECT))
                .run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
            assertEquals(2, captured.size)
            assertEquals("json_object", JSONObject(captured[0].body).getJSONObject("response_format").getString("type"))
            assertFalse(JSONObject(captured[1].body).has("response_format"))
        }
    }

    @Test
    fun chunkedWritesSplittingLinesAndUtf8CharactersAreReassembled() {
        val answer = "中文回答含多字节字符"
        val json = resultJson(answer = answer)
        val stream = delta(json) + finish("stop") + "data: [DONE]\n\n"
        val bytes = stream.toByteArray(StandardCharsets.UTF_8)
        // 找一个切点：既落在某行中间（半行），又恰好切开一个 UTF-8 多字节字符。
        var cut = -1
        for (i in 1 until bytes.size) {
            if (bytes[i].toInt() and 0xC0 == 0x80 && bytes[i - 1].toInt() and 0xC0 != 0x80) {
                val before = String(bytes.copyOfRange(0, i), StandardCharsets.UTF_8)
                if (before.substringAfterLast('\n').isNotEmpty()) { cut = i; break }
            }
        }
        assertTrue("No suitable split point found", cut > 0)
        withServer({ response, _ ->
            response.writeChunked(200, "text/event-stream", bytes.copyOfRange(0, cut), bytes.copyOfRange(cut, bytes.size))
        }) { base, _ ->
            val updates = ArrayList<String>()
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") { updates.add(it) }
            assertEquals(listOf(json), updates)
            assertEquals("$answer\n\n取材自 src-001", result)
        }
    }

    @Test
    fun bracesAndEscapedQuotesInsideStringsDoNotBreakJsonExtraction() {
        val tricky = "含 {\"x\":1} 与 \\\"转义引号\\\" 的正文"
        val json = JSONObject().put("answer", tricky).put("sources", org.json.JSONArray(listOf("src-001"))).toString()
        val noisy = "解释文字 {干扰} 在前\n```json\n$json\n```\n尾部 {噪声}"
        withServer({ response, _ ->
            sse(response, delta(noisy) + finish("stop") + "data: [DONE]\n\n")
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("$tricky\n\n取材自 src-001", result)
        }
    }

    @Test
    fun stopFinishWithoutDoneMarkerIsAccepted() {
        withServer({ response, _ ->
            // 部分局域网兼容实现发完 finish_reason 即关流，不发 [DONE]。
            sse(response, delta(resultJson()) + finish("stop"))
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun doneMarkerWithoutFinishReasonIsAccepted() {
        // 核心回归（口径 1）：收到 [DONE] 即无条件接受终止，不再要求 finish_reason 非空。
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + "data: [DONE]\n\n")
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun doneMarkerWithContentFilterIsAcceptedBecauseDoneTakesPriority() {
        // 口径 1 优先于口径 4：既有 [DONE]，即使 finish_reason 为 content_filter 也接受。
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + finish("content_filter") + "data: [DONE]\n\n")
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun contentFilterWithoutDoneReportsServerTerminationWithReason() {
        // 口径 4：无 [DONE] 且其它非空 finish_reason → 明确服务端终止文案，且含具体 reason 值。
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + finish("content_filter"))
        }) { base, _ ->
            try {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
                fail("Expected IOException for server-side termination")
            } catch (e: IOException) {
                val msg = e.message ?: ""
                assertTrue("Expected server termination wording: $msg", msg.contains("服务端终止"))
                assertTrue("Message must carry the concrete reason: $msg", msg.contains("content_filter"))
                assertFalse("Must not reuse the generic interruption wording: $msg", msg.contains("生成中断"))
            }
        }
    }

    @Test
    fun lengthFinishWithoutDoneMarkerIsAcceptedWhenFieldsComplete() {
        // 口径 3：length 且字段完整 → 接受（即使没有 [DONE]）。
        withServer({ response, _ ->
            sse(response, delta(resultJson()) + finish("length"))
        }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun lengthFinishWithoutDoneMarkerTruncatedReportsTruncation() {
        // 口径 3：length 且字段不完整 → 截断文案。
        withServer({ response, _ ->
            sse(response, delta("{\"answer\":\"半截") + finish("length"))
        }) { base, _ ->
            expectIOException("输出被截断") {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun stopWithInvalidJsonReportsInvalidResultNotTruncation() {
        // 口径 6：stop 但 JSON 无效 → 结果无效文案，不是截断文案。
        withServer({ response, _ ->
            sse(response, delta("{\"answer\":\"半截") + finish("stop") + "data: [DONE]\n\n")
        }) { base, _ ->
            expectInvalidResultNotTruncation {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun stopWithInvalidSourcesReportsInvalidResultNotTruncation() {
        // 口径 6：stop 但 sources 非法 → 结果无效文案，不是截断文案。
        withServer({ response, _ ->
            sse(response, delta(resultJson(sources = listOf("src-999"))) + finish("stop") + "data: [DONE]\n\n")
        }) { base, _ ->
            expectInvalidResultNotTruncation {
                ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            }
        }
    }

    @Test
    fun leadingWhitespaceDataLinesAreParsed() {
        // 口径 7：行首带空格/制表符的 data: 行先去除首尾空白再判断前缀，应被正确解析。
        val json = resultJson()
        val stream = "  " + delta(json) + "\t" + finish("stop") + "   data: [DONE]\n\n"
        withServer({ response, _ -> sse(response, stream) }) { base, _ ->
            val result = ApiGeneration(config(base)).run(GenerationKind.ANSWER, sources(), "问题") {}
            assertEquals("回答\n\n取材自 src-001", result)
        }
    }

    @Test
    fun unknownHostIsTranslatedAtTheLibraryLayer() {
        val cfg = ApiConfig("http://nonexistent.invalid", "key", "model")
        expectIOException("无网络或域名解析失败") {
            ApiGeneration(cfg).run(GenerationKind.ANSWER, sources(), "问题") {}
        }
        expectIOException("无网络或域名解析失败") { ApiGeneration(cfg).testConnection() }
    }

    @Test
    fun connectionRefusedSurfacesAsIOException() {
        val closed = ServerSocket()
        closed.bind(InetSocketAddress("127.0.0.1", 0))
        val port = closed.localPort
        closed.close()
        try {
            ApiGeneration(config("http://127.0.0.1:$port")).run(GenerationKind.ANSWER, sources(), "问题") {}
            fail("Expected IOException for connection refused")
        } catch (e: IOException) {
            val msg = e.message ?: ""
            assertTrue("Connection-refused message must be non-empty: '$msg'", msg.isNotBlank())
            assertTrue("Unexpected message: $msg",
                msg.contains("Connection refused") || msg.contains("拒绝"))
        }
    }

    // ---- 模型列表拉取（modelsUrl / listModels）----

    @Test
    fun modelsUrlVariantsCoverVendorPrefixesPortsQueryAndFullChatPath() {
        val cases = listOf(
            "https://api.deepseek.com" to "https://api.deepseek.com/v1/models",
            "https://api.deepseek.com/" to "https://api.deepseek.com/v1/models",
            "https://api.deepseek.com/v1" to "https://api.deepseek.com/v1/models",
            "https://api.deepseek.com/v1/" to "https://api.deepseek.com/v1/models",
            "https://open.bigmodel.cn/api/paas/v4" to "https://open.bigmodel.cn/api/paas/v4/models",
            "https://dashscope.aliyuncs.com/compatible-mode/v1" to "https://dashscope.aliyuncs.com/compatible-mode/v1/models",
            "https://api.moonshot.cn/v1" to "https://api.moonshot.cn/v1/models",
            "https://host/v1/chat/completions" to "https://host/v1/models",
            "https://host/v1/chat/completions/" to "https://host/v1/models",
            "http://192.168.1.10:11434" to "http://192.168.1.10:11434/v1/models",
            "http://192.168.1.10:11434/v1" to "http://192.168.1.10:11434/v1/models",
            "https://x.com/v1?api-version=2024-01" to "https://x.com/v1/models?api-version=2024-01",
        )
        for ((input, expected) in cases) {
            // 纯函数断言，完全离线，不发起任何连接。
            assertEquals("input=$input", expected, ApiGeneration(config(input)).modelsUrl().toString())
        }
    }

    @Test
    fun listModelsSendsGetWithBearerAndParsesIdsInServerOrder() {
        val body = JSONObject().put("object", "list").put("data", org.json.JSONArray()
            .put(JSONObject().put("id", "deepseek-reasoner"))
            .put(JSONObject().put("id", "deepseek-chat"))
            .put(JSONObject().put("id", "deepseek-reasoner"))
            .put(JSONObject().put("id", "deepseek-coder"))).toString()
        withServer({ response, _ -> response.write(200, "application/json", body) }) { base, captured ->
            val models = ApiGeneration(config(base)).listModels()
            // 保持服务端顺序、去重。
            assertEquals(listOf("deepseek-reasoner", "deepseek-chat", "deepseek-coder"), models)
            assertEquals(1, captured.size)
            assertEquals("GET", captured[0].method)
            assertEquals("/v1/models", captured[0].path)
            assertEquals("Bearer test-key", captured[0].authorization)
            assertEquals("application/json", captured[0].accept)
            assertEquals("", captured[0].body)
        }
    }

    @Test
    fun listModelsIgnoresItemsWithMissingOrNonStringIds() {
        val body = JSONObject().put("data", org.json.JSONArray()
            .put(JSONObject().put("id", "ok-model"))
            .put(JSONObject().put("id", 123))
            .put(JSONObject().put("object", "model"))
            .put("plain-string")
            .put(JSONObject().put("id", ""))
            .put(JSONObject().put("id", " "))).toString()
        withServer({ response, _ -> response.write(200, "application/json", body) }) { base, _ ->
            assertEquals(listOf("ok-model"), ApiGeneration(config(base)).listModels())
        }
    }

    @Test
    fun listModelsEmptyOrMissingDataReportsManualFallback() {
        val bodies = listOf(
            JSONObject().put("data", org.json.JSONArray()).toString(),
            JSONObject().put("object", "list").toString(),
            JSONObject().put("data", "not-an-array").toString(),
        )
        for (body in bodies) {
            withServer({ response, _ -> response.write(200, "application/json", body) }) { base, _ ->
                expectIOException("该端点未提供可用模型列表，请手动填写模型名。") {
                    ApiGeneration(config(base)).listModels()
                }
            }
        }
    }

    @Test
    fun listModelsNotFoundReportsManualFallback() {
        withServer({ response, _ -> httpError(response, 404, "{}") }) { base, _ ->
            expectIOException("该端点未提供可用模型列表，请手动填写模型名。") {
                ApiGeneration(config(base)).listModels()
            }
        }
    }

    @Test
    fun listModelsNonJsonResponseReportsInvalidListMessage() {
        withServer({ response, _ -> response.write(200, "text/html", "<html>not json</html>") }) { base, _ ->
            expectIOException("模型列表响应不是有效 JSON，无法解析。") {
                ApiGeneration(config(base)).listModels()
            }
        }
    }

    @Test
    fun listModelsUnauthorizedAndForbiddenReportInvalidKey() {
        for (code in listOf(401, 403)) {
            withServer({ response, _ -> httpError(response, code, "{\"error\":\"unauthorized\"}") }) { base, _ ->
                expectIOException("API Key 无效或无权限") {
                    ApiGeneration(config(base)).listModels()
                }
            }
        }
    }

    @Test
    fun listModelsConnectionRefusedSurfacesAsIOException() {
        val closed = ServerSocket()
        closed.bind(InetSocketAddress("127.0.0.1", 0))
        val port = closed.localPort
        closed.close()
        try {
            ApiGeneration(config("http://127.0.0.1:$port")).listModels()
            fail("Expected IOException for connection refused")
        } catch (e: IOException) {
            val msg = e.message ?: ""
            // 网络类错误统一前缀 + 后半段具体原因。
            assertTrue("Expected network prefix: $msg",
                msg.startsWith("无法获取模型列表（网络不可达、超时或连接被拒绝"))
            assertTrue("Unexpected message: $msg",
                msg.contains("Connection refused") || msg.contains("拒绝"))
        }
    }

    @Test
    fun listModelsUnknownHostIsTranslatedAtTheLibraryLayer() {
        try {
            ApiGeneration(ApiConfig("http://nonexistent.invalid", "key", "model")).listModels()
            fail("Expected IOException for unknown host")
        } catch (e: IOException) {
            val msg = e.message ?: ""
            assertTrue("Expected network prefix: $msg",
                msg.startsWith("无法获取模型列表（网络不可达、超时或连接被拒绝"))
            assertTrue("Expected concrete cause: $msg", msg.contains("无网络或域名解析失败"))
        }
    }

    @Test
    fun listModelsMessagesAndResultsNeverLeakTheApiKey() {
        val canary = "sk-LEAK-CANARY-9f8e7d6c"
        fun assertNoKey(msg: String?) {
            assertFalse("API key leaked into message: $msg", msg?.contains(canary) == true)
        }
        // 厂商错误体回显凭据时，透出前必须脱敏。
        for (code in listOf(401, 404, 500)) {
            withServer({ response, _ -> httpError(response, code, "{\"error\":\"bad key $canary\"}") }) { base, _ ->
                try {
                    ApiGeneration(ApiConfig(base, canary, "m")).listModels()
                    fail("Expected IOException")
                } catch (e: IOException) {
                    assertNoKey(e.message)
                }
            }
        }
        // 非 JSON 响应体含凭据：固定文案，不透出原文。
        withServer({ response, _ -> response.write(200, "text/plain", "oops $canary") }) { base, _ ->
            try {
                ApiGeneration(ApiConfig(base, canary, "m")).listModels()
                fail("Expected IOException")
            } catch (e: IOException) {
                assertNoKey(e.message)
            }
        }
        // 成功路径：返回内容只含模型 id。
        val body = JSONObject().put("data", org.json.JSONArray().put(JSONObject().put("id", "m-1"))).toString()
        withServer({ response, _ -> response.write(200, "application/json", body) }) { base, _ ->
            val models = ApiGeneration(ApiConfig(base, canary, "m")).listModels()
            assertEquals(listOf("m-1"), models)
            assertFalse(models.any { it.contains(canary) })
        }
    }

    @Test
    fun listModelsCancelThrowsCancellationException() {
        // 沿用既有 cancel 机制：取消后再调用，在发起连接前即抛 CancellationException。
        val generation = ApiGeneration(config("http://127.0.0.1:1"))
        generation.cancel()
        try {
            generation.listModels()
            fail("Expected CancellationException")
        } catch (expected: CancellationException) {
            // expected
        }
    }

    @Test
    fun listModelsWorksWithoutModelNameButRequiresEndpointAndKey() {
        val body = JSONObject().put("data", org.json.JSONArray().put(JSONObject().put("id", "m-1"))).toString()
        withServer({ response, _ -> response.write(200, "application/json", body) }) { base, _ ->
            // 模型名为空也能拉取：拉列表正是为了免去手填。
            assertEquals(listOf("m-1"), ApiGeneration(ApiConfig(base, "test-key", "")).listModels())
        }
        val valid = ApiConfig("http://127.0.0.1:1", "key", "")
        for (cfg in listOf(valid.copy(baseUrl = " "), valid.copy(apiKey = ""))) {
            expectIOException("请先配置") { ApiGeneration(cfg).listModels() }
        }
    }

    /** Minimal HTTP/1.1 stub: one daemon thread per connection, Connection: close semantics. */
    private class StubServer(
        private val handler: (StubResponse, List<Captured>) -> Unit,
        private val captured: MutableList<Captured>,
    ) {
        private val serverSocket = ServerSocket()
        private val acceptThread: Thread
        val port: Int

        init {
            serverSocket.bind(InetSocketAddress("127.0.0.1", 0), 16)
            port = serverSocket.localPort
            acceptThread = Thread({ acceptLoop() }, "stub-accept").apply {
                isDaemon = true
                start()
            }
        }

        private fun acceptLoop() {
            while (!serverSocket.isClosed) {
                val socket = try {
                    serverSocket.accept()
                } catch (e: IOException) {
                    break
                }
                Thread({ serve(socket) }, "stub-conn").apply { isDaemon = true }.start()
            }
        }

        @Suppress("DEPRECATION") // DataInputStream.readLine is the only line reader that does not over-read the body.
        private fun serve(socket: Socket) {
            try {
                socket.use {
                    val input = DataInputStream(it.getInputStream().buffered())
                    val requestLine = input.readLine() ?: return
                    val method = requestLine.split(" ").getOrElse(0) { "" }
                    val target = requestLine.split(" ").getOrElse(1) { "/" }
                    val path = target.substringBefore('?')
                    val query = target.substringAfter('?', "").ifEmpty { null }
                    var authorization: String? = null
                    var accept: String? = null
                    var contentLength = 0
                    while (true) {
                        val line = input.readLine() ?: break
                        if (line.isEmpty()) break
                        val name = line.substringBefore(':').trim().lowercase()
                        val value = line.substringAfter(':', "").trim()
                        if (name == "authorization") authorization = value
                        if (name == "accept") accept = value
                        if (name == "content-length") contentLength = value.toIntOrNull() ?: 0
                    }
                    val bodyBytes = ByteArray(contentLength)
                    input.readFully(bodyBytes)
                    captured.add(Captured(method, path, query, authorization, accept, String(bodyBytes, StandardCharsets.UTF_8)))
                    handler(StubResponse(it.getOutputStream()), captured)
                }
            } catch (e: IOException) {
                // Client cancelled or the test closed the connection early; nothing to report.
            }
        }

        fun close() {
            try {
                serverSocket.close()
            } catch (e: IOException) {
                // already closed
            }
            acceptThread.join(2_000)
        }
    }

    /** Writes one complete response; closing the socket afterwards ends the stream. */
    private class StubResponse(private val output: java.io.OutputStream) {
        fun write(status: Int, contentType: String, body: String) {
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            writeHead(status, contentType, bytes.size)
            output.write(bytes)
            output.flush()
        }

        /** Sends the body in separate flushed writes with a short delay, simulating chunk arrival. */
        fun writeChunked(status: Int, contentType: String, vararg chunks: ByteArray) {
            writeHead(status, contentType, chunks.sumOf { it.size })
            for (chunk in chunks) {
                output.write(chunk)
                output.flush()
                Thread.sleep(20)
            }
        }

        private fun writeHead(status: Int, contentType: String, length: Int) {
            val head = "HTTP/1.1 $status ${reason(status)}\r\n" +
                "Content-Type: $contentType\r\n" +
                "Content-Length: $length\r\n" +
                "Connection: close\r\n\r\n"
            output.write(head.toByteArray(StandardCharsets.US_ASCII))
        }

        private fun reason(status: Int): String = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            429 -> "Too Many Requests"
            500 -> "Internal Server Error"
            else -> "Status"
        }
    }
}