package cn.zhujuedepangbai.app

import android.content.Context

/**
 * 阅读进度：只记上次读到的篇章与已读集合。
 * 篇章内的滚动位置暂不持久化（S3 以「一篇一页」为阅读单位）。
 */
class ReadingProgress(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun lastStoryId(): String? = prefs.getString(KEY_LAST, null)

    fun readIds(): Set<String> = prefs.getStringSet(KEY_READ, emptySet()) ?: emptySet()

    /** 篇章实际显示后调用：记为已读并更新上次位置。 */
    fun markShown(storyId: String) {
        prefs.edit()
            .putString(KEY_LAST, storyId)
            .putStringSet(KEY_READ, readIds() + storyId)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "reading"
        const val KEY_LAST = "last_story_id"
        const val KEY_READ = "read_ids"
    }
}
