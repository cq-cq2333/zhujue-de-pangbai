package cn.zhujuedepangbai.app

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineCopyTest {
    private val day = OffsetDateTime.parse("2026-11-20T18:20:00+08:00")

    @Test
    fun monthLabelsUseChineseNumerals() {
        assertEquals("十一月", TimelineCopy.monthLabel(day))
        assertEquals("一月", TimelineCopy.monthLabel(day.withMonth(1)))
        assertEquals("十二月", TimelineCopy.monthLabel(day.withMonth(12)))
    }

    @Test
    fun axisDateShowsRangeForCrossDayStory() {
        assertEquals("11·20", TimelineCopy.axisDate(day, day))
        assertEquals(
            "11·25–27",
            TimelineCopy.axisDate(
                OffsetDateTime.parse("2026-11-25T09:14:00+08:00"),
                OffsetDateTime.parse("2026-11-27T10:06:00+08:00"),
            ),
        )
        assertEquals(
            "11·30–12·02",
            TimelineCopy.axisDate(
                OffsetDateTime.parse("2026-11-30T09:00:00+08:00"),
                OffsetDateTime.parse("2026-12-02T09:00:00+08:00"),
            ),
        )
    }

    @Test
    fun summaryShowsCountAndLatestUpdate() {
        assertEquals("共 4 篇 · 最近更新 11·29", TimelineCopy.summary(4, day.withDayOfMonth(29)))
        assertEquals("共 0 篇", TimelineCopy.summary(0, null))
    }
}
