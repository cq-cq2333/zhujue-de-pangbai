package cn.zhujuedepangbai.app

import android.content.Context

/** 默认写作风格：保存预设 ID，新章沿用；未选择时用列表第一个。 */
class StyleSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun defaultPresetId(): String = prefs.getString(KEY_DEFAULT, StylePresets.all.first().id) ?: StylePresets.all.first().id

    fun defaultPreset(): StylePreset = StylePresets.byId(defaultPresetId())

    fun setDefaultPreset(id: String) {
        val valid = StylePresets.byId(id).id
        prefs.edit().putString(KEY_DEFAULT, valid).apply()
    }

    fun protagonist(): String = prefs.getString(KEY_PROTAGONIST, "") ?: ""

    fun person(): String = prefs.getString(KEY_PERSON, "第一人称") ?: "第一人称"

    fun setContinuity(protagonist: String, person: String) {
        prefs.edit()
            .putString(KEY_PROTAGONIST, protagonist.trim())
            .putString(KEY_PERSON, person.trim())
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "style"
        const val KEY_DEFAULT = "default_preset"
        const val KEY_PROTAGONIST = "protagonist"
        const val KEY_PERSON = "person"
    }
}
