package cn.zhujuedepangbai.app

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingSessionTest {
    @Test
    fun newestUnreadStoryWinsOverLastReadPosition() {
        val stories = listOf(
            story("read", "2026-11-29T15:00:00+08:00", "2026-11-29T15:00:00+08:00", "2026-11-29T16:00:00+08:00"),
            story("unread-old", "2026-11-20T18:20:00+08:00", "2026-11-20T18:20:00+08:00", "2026-11-27T09:00:00+08:00", unread = true),
            story("unread-new", "2026-11-25T09:14:00+08:00", "2026-11-27T10:06:00+08:00", "2026-11-27T10:30:00+08:00", unread = true),
        )

        val initial = ReadingSession.initialStory(stories, lastReadId = "read", readIds = setOf("read"))

        assertEquals("unread-new", initial?.id)
    }

    @Test
    fun lastReadPositionIsRestoredWhenNothingIsUnread() {
        val stories = listOf(
            story("a", "2026-11-20T18:20:00+08:00", "2026-11-20T18:20:00+08:00", "2026-11-30T09:00:00+08:00"),
            story("b", "2026-11-27T19:01:00+08:00", "2026-11-27T19:01:06+08:00", "2026-11-27T19:20:00+08:00"),
        )

        val initial = ReadingSession.initialStory(stories, lastReadId = "a", readIds = setOf("a", "b"))

        assertEquals("a", initial?.id)
    }

    @Test
    fun newestEventIsUsedWhenThereIsNoProgressAtAll() {
        val stories = listOf(
            story("old", "2026-11-20T18:20:00+08:00", "2026-11-20T18:20:00+08:00", "2026-11-30T09:00:00+08:00"),
            story("new", "2026-11-29T15:00:00+08:00", "2026-11-29T15:00:00+08:00", "2026-11-29T16:00:00+08:00"),
        )

        val initial = ReadingSession.initialStory(stories, lastReadId = null, readIds = emptySet())

        assertEquals("new", initial?.id)
    }

    @Test
    fun storyAlreadyMarkedReadIsNotTreatedAsUnread() {
        val stories = listOf(
            story("read", "2026-11-20T18:20:00+08:00", "2026-11-20T18:20:00+08:00", "2026-11-30T09:00:00+08:00", unread = true),
            story("fresh", "2026-11-29T15:00:00+08:00", "2026-11-29T15:00:00+08:00", "2026-11-29T16:00:00+08:00"),
        )

        val initial = ReadingSession.initialStory(stories, lastReadId = null, readIds = setOf("read"))

        assertEquals("fresh", initial?.id)
    }

    @Test
    fun emptyLibraryHasNoInitialStory() {
        assertNull(ReadingSession.initialStory(emptyList(), lastReadId = null, readIds = emptySet()))
    }

    @Test
    fun timelineLabelAddsEndTimeWhenTwoStoriesEndOnTheSameDay() {
        val stories = listOf(
            story("a", "2026-11-27T08:00:00+08:00", "2026-11-27T10:06:00+08:00", "2026-11-27T11:00:00+08:00"),
            story("b", "2026-11-27T19:01:00+08:00", "2026-11-27T19:01:06+08:00", "2026-11-27T19:20:00+08:00"),
        )

        assertEquals("11月27日 10:06", ReadingSession.timelineLabel(stories[0], stories))
        assertEquals("11月27日 19:01", ReadingSession.timelineLabel(stories[1], stories))
    }

    @Test
    fun timelineLabelShowsDateRangeForCrossDayStory() {
        val stories = listOf(
            story("a", "2026-11-25T09:14:00+08:00", "2026-11-27T10:06:00+08:00", "2026-11-27T10:30:00+08:00"),
        )

        assertEquals("11月25日–27日", ReadingSession.timelineLabel(stories[0], stories))
    }

    private fun story(
        id: String,
        start: String,
        end: String,
        generated: String,
        unread: Boolean = false,
    ) = Story(
        id = id,
        title = id,
        excerpt = "片段",
        body = "正文",
        eventStart = OffsetDateTime.parse(start),
        eventEnd = OffsetDateTime.parse(end),
        generatedAt = OffsetDateTime.parse(generated),
        unread = unread,
    )
}
