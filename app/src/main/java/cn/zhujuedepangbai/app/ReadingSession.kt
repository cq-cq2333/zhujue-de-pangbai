package cn.zhujuedepangbai.app

/**
 * 阅读会话的纯逻辑：初始篇章选择与时间轴文案。
 * 不依赖 Android，便于 JVM 单测覆盖排序、未读与同日多篇规则。
 */
object ReadingSession {
    /**
     * 打开应用时停在哪一篇：
     * 1. 有未读篇章 → 取「最近成章」（generatedAt 最大）的未读篇；
     * 2. 否则回到上次读到的篇章；
     * 3. 都没有 → 时间轴末篇（事件时间最新）。
     */
    fun initialStory(stories: List<Story>, lastReadId: String?, readIds: Set<String>): Story? {
        if (stories.isEmpty()) return null
        val unread = stories.filter { it.unread && it.id !in readIds }
        if (unread.isNotEmpty()) return unread.maxByOrNull { it.generatedAt }
        return stories.firstOrNull { it.id == lastReadId } ?: stories.last()
    }

    /**
     * 时间轴刻度文案。单位是一篇故事：跨天显示起止，同日多篇用结束时间区分。
     * 例：11月25日–27日 / 11月27日 19:01
     */
    fun timelineLabel(story: Story, stories: List<Story>): String {
        val start = story.eventStart.toLocalDate()
        val end = story.eventEnd.toLocalDate()
        val date = if (start == end) {
            "${start.monthValue}月${start.dayOfMonth}日"
        } else {
            "${start.monthValue}月${start.dayOfMonth}日–${end.dayOfMonth}日"
        }
        // 跨天篇章已用起止日期区分，不再补时间。
        if (start != end) return date
        val sameDayCount = stories.count { it.eventEnd.toLocalDate() == end }
        if (sameDayCount <= 1) return date
        return "$date ${"%02d:%02d".format(story.eventEnd.hour, story.eventEnd.minute)}"
    }
}
