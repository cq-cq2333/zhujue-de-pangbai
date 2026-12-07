package cn.zhujuedepangbai.app

import java.time.OffsetDateTime

/** 首页时间轴上的日期文案：月份用汉字，刻度用「月·日」，跨天显示区间。 */
object TimelineCopy {
    private val monthNames = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二")

    fun monthLabel(date: OffsetDateTime): String = "${monthNames[date.monthValue - 1]}月"

    fun axisDate(start: OffsetDateTime, end: OffsetDateTime): String {
        val startText = "%d·%02d".format(start.monthValue, start.dayOfMonth)
        if (start.toLocalDate() == end.toLocalDate()) return startText
        return if (start.year == end.year && start.month == end.month) {
            "$startText–%02d".format(end.dayOfMonth)
        } else {
            "$startText–%d·%02d".format(end.monthValue, end.dayOfMonth)
        }
    }

    fun summary(total: Int, latest: OffsetDateTime?): String =
        if (latest == null) {
            "共 $total 篇"
        } else {
            "共 $total 篇 · 最近更新 %d·%02d".format(latest.monthValue, latest.dayOfMonth)
        }
}
