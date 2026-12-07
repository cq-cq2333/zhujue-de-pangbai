package cn.zhujuedepangbai.app

/**
 * 成章判定：只有出现明确决定、转折或结果时才值得写一章。
 * 普通讨论、跨午夜本身都不触发；同一天可以因独立事件生成第二篇。
 */
object ChapterPolicy {
    private val turningWords = listOf(
        "回信", "回复", "答复", "决定", "结果", "约你", "约我",
        "定了", "确定", "答应", "拒绝", "通知", "面试", "通过", "收到",
    )

    fun isTurningPoint(text: String): Boolean = turningWords.any { text.contains(it) }

    /** 去重键：事件内最新一条素材的 ID。同一进展重复触发只保留一份。 */
    fun progressKey(entryIds: List<Long>): Long = entryIds.maxOrNull() ?: 0L
}
