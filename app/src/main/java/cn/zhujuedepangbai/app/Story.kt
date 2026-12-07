package cn.zhujuedepangbai.app

import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONArray

/**
 * 一篇已生成的故事。S3 只负责阅读所需字段；素材关联与风格版本在后续阶段补齐。
 * 事件时间与成章时间分开保存：时间轴按事件结束时间排序，「最近成章」另算。
 */
data class Story(
    val id: String,
    val title: String,
    val excerpt: String,
    val body: String,
    val eventStart: OffsetDateTime,
    val eventEnd: OffsetDateTime,
    val generatedAt: OffsetDateTime,
    val unread: Boolean,
    val sources: List<String> = emptyList(),
    val styleName: String = "",
    val styleId: String = "",
    val chapterId: Long = 0L,
    val eventId: Long = 0L,
    val progressKey: Long = 0L,
) {
    /** 首页展示的事件日期；跨天显示起止，同日只显示一天。 */
    val eventDateLabel: String
        get() {
            val start = eventStart.toLocalDate()
            val end = eventEnd.toLocalDate()
            val date = DateTimeFormatter.ofPattern("yyyy年M月d日")
            val monthDay = DateTimeFormatter.ofPattern("M月d日")
            return when {
                start == end -> start.format(date)
                start.year == end.year && start.month == end.month ->
                    "${start.format(date)}–${end.dayOfMonth}日"
                start.year == end.year -> "${start.format(date)}–${end.format(monthDay)}"
                else -> "${start.format(date)}–${end.format(date)}"
            }
        }
}

/**
 * 解析章节素材 JSON。纯 JVM 实现，便于在 JVM 单测里直接验证排序与日期规则。
 * 时间轴顺序：事件结束时间升序，同一结束时间用稳定 ID 定序。
 */
object StoryParser {
    fun parse(json: String): List<Story> {
        val array = JSONArray(json)
        val stories = ArrayList<Story>(array.length())
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            stories += Story(
                id = item.getString("id"),
                title = item.getString("title"),
                excerpt = item.getString("excerpt"),
                body = item.getString("body"),
                eventStart = OffsetDateTime.parse(item.getString("event_start")),
                eventEnd = OffsetDateTime.parse(item.getString("event_end")),
                generatedAt = OffsetDateTime.parse(item.getString("generated_at")),
                unread = item.optBoolean("unread", false),
            )
        }
        return stories.sortedWith(compareBy<Story> { it.eventEnd }.thenBy { it.id })
    }
}

