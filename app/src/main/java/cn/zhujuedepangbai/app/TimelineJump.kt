package cn.zhujuedepangbai.app

import java.time.LocalDate

/** 首页时间轴按日期跳转：优先落在事件日期范围内，否则落到之后最近一篇。 */
object TimelineJump {
    fun contains(story: Story, day: LocalDate): Boolean {
        val start = story.eventStart.toLocalDate()
        val end = story.eventEnd.toLocalDate()
        return !day.isBefore(start) && !day.isAfter(end)
    }

    fun targetIndex(stories: List<Story>, day: LocalDate): Int {
        if (stories.isEmpty()) return -1
        val exact = stories.indexOfFirst { contains(it, day) }
        if (exact >= 0) return exact
        val next = stories.indexOfFirst { !it.eventStart.toLocalDate().isBefore(day) }
        return if (next >= 0) next else stories.lastIndex
    }
}
