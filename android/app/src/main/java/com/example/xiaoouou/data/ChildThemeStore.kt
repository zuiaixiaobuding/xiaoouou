package com.example.xiaoouou.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 单个宝宝的外观设置。
 *
 * @param themePresetId 主题色预设 id（见 ui.theme.ThemePreset），0 表示粉色
 * @param customColor   自定义主题色 ARGB；0 表示不启用
 * @param bgColor       自定义背景色 ARGB；0 表示跟随主题
 * @param bgImagePath   自定义背景图（应用私有目录内的绝对路径）；空表示无
 */
data class ChildTheme(
    val themePresetId: Int = 0,
    val customColor: Int = 0,
    val bgColor: Int = 0,
    val bgImagePath: String = ""
) {
    val hasBackground: Boolean
        get() = bgColor != 0 || bgImagePath.isNotBlank()
}

/**
 * 按宝宝维度存取外观设置。
 *
 * 用 DataStore 而不是给 children 表加字段：外观属于界面偏好，
 * 不需要参与数据库迁移，也不会影响备份/恢复的数据语义。
 */
class ChildThemeStore(private val context: Context) {

    private fun keyPreset(childId: Long) = intPreferencesKey("theme_preset_$childId")
    private fun keyCustom(childId: Long) = intPreferencesKey("theme_custom_$childId")
    private fun keyBgColor(childId: Long) = intPreferencesKey("theme_bg_color_$childId")
    private fun keyBgImage(childId: Long) = stringPreferencesKey("theme_bg_image_$childId")

    fun observe(childId: Long): Flow<ChildTheme> = context.dataStore.data.map { prefs ->
        ChildTheme(
            themePresetId = prefs[keyPreset(childId)] ?: 0,
            customColor = prefs[keyCustom(childId)] ?: 0,
            bgColor = prefs[keyBgColor(childId)] ?: 0,
            bgImagePath = prefs[keyBgImage(childId)] ?: ""
        )
    }

    suspend fun setPreset(childId: Long, presetId: Int, clearCustom: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[keyPreset(childId)] = presetId
            if (clearCustom) prefs[keyCustom(childId)] = 0
        }
    }

    suspend fun setCustomColor(childId: Long, argb: Int) {
        context.dataStore.edit { prefs -> prefs[keyCustom(childId)] = argb }
    }

    suspend fun setBgColor(childId: Long, argb: Int) {
        context.dataStore.edit { prefs -> prefs[keyBgColor(childId)] = argb }
    }

    suspend fun setBgImage(childId: Long, path: String) {
        context.dataStore.edit { prefs -> prefs[keyBgImage(childId)] = path }
    }

    suspend fun clearBackground(childId: Long) {
        context.dataStore.edit { prefs ->
            prefs[keyBgColor(childId)] = 0
            prefs[keyBgImage(childId)] = ""
        }
    }
}
