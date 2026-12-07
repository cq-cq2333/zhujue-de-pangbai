package cn.zhujuedepangbai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryParserTest {
    @Test
    fun storiesAreOrderedByEventEndTime() {
        val stories = StoryParser.parse(
            """
            [
              ${story("b", "2026-11-29T15:00:00+08:00", "2026-11-29T15:00:00+08:00")},
              ${story("a", "2026-11-25T09:14:00+08:00", "2026-11-27T10:06:00+08:00")}
            ]
            """.trimIndent(),
        )

        assertEquals(listOf("a", "b"), stories.map { it.id })
    }

    @Test
    fun sameDayStoriesKeepStableIdOrder() {
        val stories = StoryParser.parse(
            """
            [
              ${story("z", "2026-11-27T19:01:00+08:00", "2026-11-27T19:01:06+08:00")},
              ${story("m", "2026-11-27T19:01:00+08:00", "2026-11-27T19:01:06+08:00")}
            ]
            """.trimIndent(),
        )

        assertEquals(listOf("m", "z"), stories.map { it.id })
    }

    @Test
    fun crossDayEventLabelShowsStartAndEndDay() {
        val story = StoryParser.parse(
            """[${story("a", "2026-11-25T09:14:00+08:00", "2026-11-27T10:06:00+08:00")}]""",
        ).single()

        assertEquals("2026年11月25日–27日", story.eventDateLabel)
    }

    @Test
    fun singleDayEventLabelShowsOneDate() {
        val story = StoryParser.parse(
            """[${story("a", "2026-11-27T19:01:00+08:00", "2026-11-27T19:01:06+08:00")}]""",
        ).single()

        assertEquals("2026年11月27日", story.eventDateLabel)
    }

    @Test
    fun emptyArrayProducesEmptyLibrary() {
        assertTrue(StoryParser.parse("[]").isEmpty())
    }

    @Test
    fun unreadDefaultsToFalseWhenFieldIsMissing() {
        val story = StoryParser.parse(
            """[${story("a", "2026-11-27T19:01:00+08:00", "2026-11-27T19:01:06+08:00", unread = null)}]""",
        ).single()

        assertFalse(story.unread)
    }

    private fun story(id: String, start: String, end: String, unread: Boolean? = true): String {
        val unreadField = if (unread == null) "" else ",\n          \"unread\": $unread"
        return """
        {
          "id": "$id",
          "title": "$id",
          "excerpt": "片段",
          "body": "正文",
          "event_start": "$start",
          "event_end": "$end",
          "generated_at": "$end"$unreadField
        }
        """.trimIndent()
    }
}
