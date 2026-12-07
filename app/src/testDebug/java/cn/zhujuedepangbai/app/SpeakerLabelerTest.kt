package cn.zhujuedepangbai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerLabelerTest {
    @Test
    fun protagonistSimilarityWinsOverOthers() {
        val labeler = SpeakerLabeler(floatArrayOf(1f, 0f, 0f))
        assertEquals(SpeakerLabeler.PROTAGONIST, labeler.label(floatArrayOf(0.9f, 0.1f, 0f)))
    }

    @Test
    fun distinctOthersAreClusteredSeparately() {
        val labeler = SpeakerLabeler(null)
        assertEquals("其他人1", labeler.label(floatArrayOf(1f, 0f, 0f)))
        assertEquals("其他人2", labeler.label(floatArrayOf(0f, 1f, 0f)))
        // 与第一个聚类中心接近，应回到「其他人1」而不是新开一类。
        assertEquals("其他人1", labeler.label(floatArrayOf(0.95f, 0.05f, 0f)))
    }

    @Test
    fun cosineHandlesSameAndOrthogonalVectors() {
        assertTrue(SpeakerLabeler.cosine(floatArrayOf(1f, 2f, 3f), floatArrayOf(1f, 2f, 3f)) > 0.999f)
        assertEquals(0f, SpeakerLabeler.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 0.0001f)
    }
}
