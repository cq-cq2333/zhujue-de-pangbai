package cn.zhujuedepangbai.app

import android.content.Context

/** 新手引导完成后，第一次进首页时提示点开「记录」。 */
object RecordingGuide {
    private const val PREFS = "recording-guide"
    private const val KEY_PENDING = "pending"
    private const val KEY_DONE = "done"

    fun request(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_PENDING, true)
            .putBoolean(KEY_DONE, false)
            .apply()
    }

    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PENDING, false) && !prefs.getBoolean(KEY_DONE, false)
    }

    /** 返回是否确实展示过提示；调用后不再展示。 */
    fun consume(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val shown = prefs.getBoolean(KEY_PENDING, false) && !prefs.getBoolean(KEY_DONE, false)
        prefs.edit().putBoolean(KEY_PENDING, false).putBoolean(KEY_DONE, true).apply()
        return shown
    }
}
