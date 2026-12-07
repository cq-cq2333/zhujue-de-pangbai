package cn.zhujuedepangbai.app

/**
 * 录音策略：纯逻辑，便于 JVM 单测。存储阈值按原音保留与否区分，
 * 空间不足时停止采集并给出可见提示。
 */
object RecordingPolicy {
    const val MIN_FREE_BYTES = 50L * 1024 * 1024
    const val KEEP_AUDIO_PREF = "keep_audio"

    fun storageLow(usableBytes: Long): Boolean = usableBytes < MIN_FREE_BYTES
}
