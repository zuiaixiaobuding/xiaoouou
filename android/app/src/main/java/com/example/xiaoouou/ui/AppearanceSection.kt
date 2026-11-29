package com.example.xiaoouou.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.ChildTheme
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.ThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 自定义色 / 背景色的候选色板。 */
private val SWATCHES = listOf(
    Color(0xFFF48FB1), // 粉
    Color(0xFF64B5F6), // 蓝
    Color(0xFF81C784), // 绿
    Color(0xFFBA8FE0), // 紫
    Color(0xFFFFB176), // 橙
    Color(0xFFE57373), // 红
    Color(0xFF4DB6AC), // 青
    Color(0xFFFFD54F), // 黄
    Color(0xFF90A4AE), // 灰蓝
    Color(0xFFA1887F), // 咖
    Color(0xFF7E57C2), // 深紫
    Color(0xFF4FC3F7)  // 天蓝
)

/** 背景可选的浅色（自定义背景色）。 */
private val BG_SWATCHES = listOf(
    Color(0xFFFFFBFB),
    Color(0xFFFDF3F6),
    Color(0xFFF1F7FF),
    Color(0xFFF1FAF3),
    Color(0xFFF7F1FF),
    Color(0xFFFFF7EC),
    Color(0xFFEFEFEF),
    Color(0xFF22212A)
)

/**
 * 把用户选的图片复制到应用私有目录。
 *
 * 不能只存 content:// URI：相册授予的读权限是临时的，
 * 进程重启后大概率失效，背景会变成空白。
 */
private fun copyBgImageToAppStorage(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "backgrounds")
        if (!dir.exists() && !dir.mkdirs()) return null
        val target = File(dir, "bg_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        // 清掉旧背景图，避免越攒越多
        dir.listFiles()?.forEach { f ->
            if (f.absolutePath != target.absolutePath) f.delete()
        }
        target.absolutePath
    } catch (t: Throwable) {
        null
    }
}

fun handleBgImage(uri: Uri, context: Context, viewModel: SettingsViewModel) {    val path = copyBgImageToAppStorage(context, uri)
    if (path == null) {
        Toast.makeText(context, "背景图保存失败", Toast.LENGTH_SHORT).show()
    } else {
        viewModel.setBackgroundImage(path)
        Toast.makeText(context, "背景图已设置", Toast.LENGTH_SHORT).show()
    }
}

/**
 * 外观设置：主题色、背景色、背景图。
 * 全部按「当前宝宝」独立保存。
 */
@Composable
fun AppearanceSection(
    theme: ChildTheme,
    onPreset: (Int) -> Unit,
    onCustomColor: (Int) -> Unit,
    onBgColor: (Int) -> Unit,
    onPickImage: () -> Unit,
    onClearBg: () -> Unit
) {
    var showCustomColors by remember { mutableStateOf(false) }
    var showBgColors by remember { mutableStateOf(false) }
    var showBgImageDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ---------- 主题色 ----------
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CardSurface)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Palette, null, tint = PeachPinkDeep, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("主题色", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "每个宝宝可以有自己的颜色，比如男宝蓝色、女宝粉色",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemePreset.entries.forEach { preset ->
                    val selected = theme.customColor == 0 && theme.themePresetId == preset.id
                    ColorDot(preset.seed, selected, preset.label) { onPreset(preset.id) }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showCustomColors = !showCustomColors },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    if (showCustomColors) "收起更多颜色" else "更多颜色",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (showCustomColors) {
                Spacer(Modifier.height(10.dp))
                SwatchGrid(
                    colors = SWATCHES,
                    selected = theme.customColor,
                    onPick = onCustomColor
                )
            }
        }

        // ---------- 背景 ----------
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CardSurface)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Image, null, tint = PeachPinkDeep, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("背景", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "可以选纯色，也可以从相册挑一张图作为背景",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showBgColors = !showBgColors },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("背景颜色", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { showBgImageDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("背景图片", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (showBgColors) {
                Spacer(Modifier.height(10.dp))
                SwatchGrid(
                    colors = BG_SWATCHES,
                    selected = theme.bgColor,
                    onPick = onBgColor
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "提示：背景色会显示在所有页面最底层",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (theme.hasBackground) {
                Spacer(Modifier.height(10.dp))
                val desc = buildString {
                    if (theme.bgImagePath.isNotBlank()) append("已设置背景图")
                    if (theme.bgColor != 0) {
                        if (isNotEmpty()) append(" + ")
                        append("已设置背景色")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        desc,
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachPinkDeep,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onClearBg,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("恢复默认", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (showBgImageDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBgImageDialog = false },
            title = { Text("背景图片") },
            text = { Text("从相册选择一张图片作为当前宝宝的背景。图片会复制到应用内，删除相册原图不影响。") },
            confirmButton = {
                Button(
                    onClick = {
                        showBgImageDialog = false
                        onPickImage()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                ) { Text("去选择") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showBgImageDialog = false }
                ) { Text("取消") }
            }
        )
    }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    else Modifier
                )
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SwatchGrid(colors: List<Color>, selected: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c ->
                    val argb = c.toArgbInt()
                    val isSelected = selected == argb
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(c)
                            .then(
                                if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                            .clickable { onPick(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt()
)
