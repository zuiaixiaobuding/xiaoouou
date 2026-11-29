package com.example.xiaoouou.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---------------- 基础色板 ----------------

val CreamWhite = Color(0xFFFFF8F8)
val CardWhite = Color(0xFFFFFFFF)
val SoftShadowPink = Color(0xFFE9D4DA)

val InkWarm = Color(0xFF4A3B40)
val InkWarmMuted = Color(0xFF7A6A70)

val MintAccent = Color(0xFF8BC6A6)
val MintAccentDark = Color(0xFF5E9C7C)
val ButterAccent = Color(0xFFFFD79C)
val ButterAccentDark = Color(0xFFB98A4E)

val DarkSurface = Color(0xFF2A2226)
val DarkSurfaceVariant = Color(0xFF3A3035)
val DarkOnSurface = Color(0xFFF6EEF0)
val DarkBackground = Color(0xFF221B1F)

// ---------------- 主题色（可按宝宝切换） ----------------

/**
 * 一套主题色。
 *
 * [base]  主色（按钮、强调）
 * [deep]  深一档（标题、图标）
 * [light] 容器色（浅底、选中态）
 * [pageBg] 页面背景
 */
@Immutable
data class AccentColors(
    val base: Color,
    val deep: Color,
    val light: Color,
    val pageBg: Color
)

/** 主题色预设。id 与设置页选项一一对应。 */
enum class ThemePreset(val id: Int, val label: String, val seed: Color) {
    PINK(0, "粉色", Color(0xFFF48FB1)),
    BLUE(1, "蓝色", Color(0xFF64B5F6)),
    GREEN(2, "绿色", Color(0xFF81C784)),
    PURPLE(3, "紫色", Color(0xFFBA8FE0)),
    ORANGE(4, "橙色", Color(0xFFFFB176));

    companion object {
        fun of(id: Int): ThemePreset = entries.firstOrNull { it.id == id } ?: PINK
    }
}

/** 把颜色按比例混向白色（amount 越大越白）。 */
private fun towardWhite(c: Color, amount: Float): Color = Color(
    red = c.red + (1f - c.red) * amount,
    green = c.green + (1f - c.green) * amount,
    blue = c.blue + (1f - c.blue) * amount
)

/** 把颜色按比例混向黑色。 */
private fun towardBlack(c: Color, amount: Float): Color = Color(
    red = c.red * (1f - amount),
    green = c.green * (1f - amount),
    blue = c.blue * (1f - amount)
)

/**
 * 由种子色推导一整套主题色。
 *
 * 深色模式下 [AccentColors.light] 必须是「深底浅字」的容器色，
 * 否则会重现白底白字看不清的问题。
 */
fun accentColorsOf(seed: Color, dark: Boolean): AccentColors = if (dark) {
    AccentColors(
        base = seed,
        deep = towardWhite(seed, 0.18f),
        light = Color(
            red = seed.red * 0.28f + DarkSurface.red * 0.72f,
            green = seed.green * 0.28f + DarkSurface.green * 0.72f,
            blue = seed.blue * 0.28f + DarkSurface.blue * 0.72f
        ),
        pageBg = DarkBackground
    )
} else {
    AccentColors(
        base = seed,
        deep = towardBlack(seed, 0.14f),
        light = towardWhite(seed, 0.80f),
        pageBg = towardWhite(seed, 0.94f)
    )
}

private val DefaultAccent = accentColorsOf(ThemePreset.PINK.seed, dark = false)

val LocalAccentColors = staticCompositionLocalOf { DefaultAccent }

/** 是否处于深色模式（供少数需要分支判断的组件使用）。 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

// ---------------- 兼容旧代码的取色入口 ----------------
// 这些名字在多个页面里被大量使用。改成「读 CompositionLocal 的 getter」后，
// 所有调用点无需改动即可跟随主题切换。

val PeachPink: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAccentColors.current.base

val PeachPinkDeep: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAccentColors.current.deep

val PeachPinkLight: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAccentColors.current.light

val PeachPinkTint: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAccentColors.current.light

/** 页面背景色（跟随主题 / 宝宝自定义背景色）。 */
val PageBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAccentColors.current.pageBg

/** 卡片表面色：深色模式下必须是深色，否则会出现白底白字。 */
val CardSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalIsDarkTheme.current) DarkSurface else CardWhite

/**
 * 这个背景色算不算「浅色」。
 *
 * 用于自定义背景色时决定文字用深色还是浅色，避免出现白底白字、黑底黑字。
 */
fun Color.isLightBackground(): Boolean {
    val luminance = 0.299f * red + 0.587f * green + 0.114f * blue
    return luminance > 0.6f
}
