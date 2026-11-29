package com.example.xiaoouou.ui.theme

import java.util.Calendar
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_SYSTEM
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_TIME
import com.example.xiaoouou.data.DARK_MODE_FORCE_OFF
import com.example.xiaoouou.data.DARK_MODE_FORCE_ON
import com.example.xiaoouou.data.SettingsRepository

private fun lightScheme(a: AccentColors) = lightColorScheme(
    primary = a.base,
    onPrimary = Color.White,
    primaryContainer = a.light,
    onPrimaryContainer = InkWarm,

    secondary = MintAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7F3EC),
    onSecondaryContainer = InkWarm,

    tertiary = ButterAccent,
    onTertiary = InkWarm,
    tertiaryContainer = Color(0xFFFFF1DC),
    onTertiaryContainer = InkWarm,

    background = a.pageBg,
    onBackground = InkWarm,
    surface = CardWhite,
    onSurface = InkWarm,
    surfaceVariant = a.light,
    onSurfaceVariant = InkWarmMuted,

    outline = SoftShadowPink,
    outlineVariant = Color(0xFFF1E4E8),

    error = Color(0xFFB71C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFBDDDD),
    onErrorContainer = Color(0xFF7A1010)
)

private fun darkScheme(a: AccentColors) = darkColorScheme(
    primary = a.base,
    onPrimary = Color(0xFF1B1216),
    primaryContainer = a.light,
    onPrimaryContainer = DarkOnSurface,

    secondary = MintAccentDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E4A3B),
    onSecondaryContainer = Color(0xFFE7F3EC),

    tertiary = ButterAccentDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF4A3524),
    onTertiaryContainer = Color(0xFFFFF1DC),

    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC9B9BF),

    outline = Color(0xFF5A4A51),
    outlineVariant = Color(0xFF40363C),

    error = Color(0xFFEF5350),
    onError = Color.White,
    errorContainer = Color(0xFF5A2020),
    onErrorContainer = Color(0xFFFBDDDD)
)

private val WarmShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

fun resolveDarkTheme(override: Int, systemDark: Boolean): Boolean {
    return when (override) {
        DARK_MODE_FOLLOW_SYSTEM -> systemDark
        DARK_MODE_FOLLOW_TIME -> SettingsRepository.isNightTime(
            Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
        DARK_MODE_FORCE_OFF -> false
        DARK_MODE_FORCE_ON -> true
        else -> systemDark
    }
}

/**
 * 应用主题。
 *
 * @param accentSeed 当前宝宝的主题色种子；null 表示用默认粉色。
 *   所有页面通过 PeachPink / PeachPinkDeep / PeachPinkLight 读取，
 *   因此换一个种子就能全局换色。
 */
@Composable
fun 小欧欧Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentSeed: Color? = null,
    /** 字号缩放倍数：1.0 = 标准。只影响文字，不影响控件尺寸。 */
    fontScale: Float = 1f,
    content: @Composable () -> Unit
) {
    // 切换深色模式时整棵树都会重组，配色对象必须缓存：
    // 每次重组都新建 ColorScheme 会让「所有读取配色的节点」全部失效
    val accent = remember(accentSeed, darkTheme) {
        accentColorsOf(
            seed = accentSeed ?: ThemePreset.PINK.seed,
            dark = darkTheme
        )
    }
    val colorScheme = remember(accent, darkTheme) {
        if (darkTheme) darkScheme(accent) else lightScheme(accent)
    }

    // 叠乘系统字号，保证用户在系统设置里调大字体时仍然生效
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, fontScale) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * fontScale
        )
    }

    CompositionLocalProvider(
        LocalAccentColors provides accent,
        LocalIsDarkTheme provides darkTheme,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = WarmShapes,
            content = content
        )
    }
}
