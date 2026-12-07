package cn.zhujuedepangbai.app

/**
 * 录音策略：纯逻辑，便于 JVM 单测。存储阈值按原音保留与否区分，
 * 空间不足时停止采集并给出可见提示。
 */
object RecordingPolicy {
    const val MIN_FREE_BYTES = 50L * 1024 * 1024
    const val KEEP_AUDIO_PREF = "keep_audio"

    fun storageLow(usableBytes: Long): Boolean = usableBytes < MIN_FREE_BYTES

    /**
     * 记录页首次进入横幅：仅引导进入、未录音且尚无录音素材（转写/未定稿）时显示。
     * 引导首章会写入一条手记素材，故不能按「素材列表为空」判断。
     */
    fun firstRecordBanner(guideStart: Boolean, active: Boolean, hasRecorded: Boolean): Boolean =
        guideStart && !active && !hasRecorded
}
