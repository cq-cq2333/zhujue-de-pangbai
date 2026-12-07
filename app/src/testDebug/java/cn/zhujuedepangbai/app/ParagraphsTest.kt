package cn.zhujuedepangbai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParagraphsTest {
    @Test
    fun longSingleBlockGetsBlankLinesBetweenSentenceGroups() {
        val body = "第一句。第二句。第三句。第四句。第五句。第六句。"
        val result = Paragraphs.paragraphize(body, sentencesPerParagraph = 2)
        assertEquals(3, result.split("\n\n").size)
        assertTrue(result.contains("第一句。第二句。"))
    }

    @Test
    fun existingParagraphsAreLeftAlone() {
        val body = "第一段。\n\n第二段。"
        assertEquals(body, Paragraphs.paragraphize(body))
    }

    @Test
    fun shortTextAndEmptyTextAreUnchanged() {
        assertEquals("只有一句。", Paragraphs.paragraphize("只有一句。"))
        assertEquals("", Paragraphs.paragraphize(""))
    }
}
