package cn.zhujuedepangbai.app

/** 一个生成 API 服务商预设：Base URL 与默认模型。自定义项留空由用户填写。 */
data class ApiProvider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val defaultModel: String,
)

object ApiProviders {
    const val CUSTOM_ID = "custom"

    val all: List<ApiProvider> = listOf(
        ApiProvider("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-flash"),
        ApiProvider("qwen", "通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
        ApiProvider("kimi", "Kimi", "https://api.moonshot.cn/v1", "moonshot-v1-8k"),
        ApiProvider("zhipu", "智谱", "https://open.bigmodel.cn/api/paas/v4", "glm-4-flash"),
        ApiProvider("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
        ApiProvider("siliconflow", "硅基流动", "https://api.siliconflow.cn/v1", "deepseek-ai/DeepSeek-V3"),
        ApiProvider(CUSTOM_ID, "自定义", "", ""),
    )

    fun byId(id: String): ApiProvider = all.firstOrNull { it.id == id } ?: all.last()
}
