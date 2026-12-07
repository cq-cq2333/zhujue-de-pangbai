package cn.zhujuedepangbai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterPolicyTest {
    @Test
    fun replyIsATurningPoint() {
        assertTrue(ChapterPolicy.isTurningPoint("对方回信了，原话是「想约你下周聊聊」。"))
    }

    @Test
    fun ordinaryDiscussionDoesNotTriggerAChapter() {
        assertFalse(ChapterPolicy.isTurningPoint("晚饭时又聊起那份工作，我还在琢磨简历里的项目怎么写。"))
    }

    @Test
    fun crossMidnightAloneIsNotATurningPoint() {
        assertFalse(ChapterPolicy.isTurningPoint("今天就这样，先睡了，明天再想。"))
    }

    @Test
    fun decisionAndResultWordsAlsoTrigger() {
        assertTrue(ChapterPolicy.isTurningPoint("最后我决定把简历发出去。"))
        assertTrue(ChapterPolicy.isTurningPoint("面试结果是过了。"))
    }

    @Test
    fun progressKeyUsesNewestEntryId() {
        assertEquals(17L, ChapterPolicy.progressKey(listOf(3L, 17L, 9L)))
        assertEquals(0L, ChapterPolicy.progressKey(emptyList()))
    }
}
