package cn.zhujuedepangbai.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingPolicyTest {
    @Test
    fun storageIsLowBelowFiftyMegabytes() {
        assertTrue(RecordingPolicy.storageLow(RecordingPolicy.MIN_FREE_BYTES - 1))
    }

    @Test
    fun storageIsEnoughAtThresholdAndAbove() {
        assertFalse(RecordingPolicy.storageLow(RecordingPolicy.MIN_FREE_BYTES))
        assertFalse(RecordingPolicy.storageLow(RecordingPolicy.MIN_FREE_BYTES + 1024))
    }
}
