package cn.zhujuedepangbai.app

import java.time.LocalDate
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineJumpTest {
    private fun story(id: String, start: String, end: String) = Story(
        id = id,
        title = id,
        excerpt = "",
        body = "",
        eventStart = OffsetDateTime.parse(start),
        eventEnd = OffsetDateTime.parse(end),
        generatedAt = OffsetDateTime.parse(end),
        unread = false,
    )

    private val stories = listOf(
        story("a", "2026-11-20T10:00:00+08:00", "2026-11-20T12:00:00+08:00"),
        story("b", "2026-11-25T10:00:00+08:00", "2026-11-27T12:00:00+08:00"),
    )

    @Test
    fun exactDayInsideRangeWins() {
        assertEquals(1, TimelineJump.targetIndex(stories, LocalDate.of(2026, 11, 26)))
        assertTrue(TimelineJump.contains(stories[1], LocalDate.of(2026, 11, 25)))
        assertFalse(TimelineJump.contains(stories[1], LocalDate.of(2026, 11, 28)))
    }

    @Test
    fun dayBetweenChaptersJumpsForward() {
        assertEquals(1, TimelineJump.targetIndex(stories, LocalDate.of(2026, 11, 23)))
    }

    @Test
    fun dayBeforeFirstJumpsToFirst() {
        assertEquals(0, TimelineJump.targetIndex(stories, LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun dayAfterLastJumpsToLast() {
        assertEquals(1, TimelineJump.targetIndex(stories, LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun emptyLibraryHasNoTarget() {
        assertEquals(-1, TimelineJump.targetIndex(emptyList(), LocalDate.of(2026, 11, 26)))
    }
}
