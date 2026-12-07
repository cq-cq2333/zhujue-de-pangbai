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

    @Test
    fun firstRecordBannerShowsOnGuideEntryWithoutRecordedMaterial() {
        // 引导首章的手记素材不算录音素材，不挡横幅
        assertTrue(RecordingPolicy.firstRecordBanner(guideStart = true, active = false, hasRecorded = false))
    }

    @Test
    fun firstRecordBannerHiddenWhileRecordingOrAfterRecorded() {
        assertFalse(RecordingPolicy.firstRecordBanner(guideStart = true, active = true, hasRecorded = false))
        assertFalse(RecordingPolicy.firstRecordBanner(guideStart = true, active = false, hasRecorded = true))
    }

    @Test
    fun firstRecordBannerHiddenWithoutGuideStart() {
        assertFalse(RecordingPolicy.firstRecordBanner(guideStart = false, active = false, hasRecorded = false))
    }
}
