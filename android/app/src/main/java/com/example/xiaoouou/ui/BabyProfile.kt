package com.example.xiaoouou.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PageBackground
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight
import com.example.xiaoouou.util.DateUtils
import com.example.xiaoouou.util.DateTimePickerHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 把相册选的头像复制到私有目录，避免临时授权失效。 */
fun saveAvatarToAppStorage(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "avatars")
        if (!dir.exists() && !dir.mkdirs()) return null
        val target = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        dir.listFiles()?.forEach { f ->
            if (f.absolutePath != target.absolutePath) f.delete()
        }
        target.absolutePath
    } catch (t: Throwable) {
        null
    }
}

private fun formatBirth(birthDate: Long): String =
    SimpleDateFormat("yyyy年MM月dd日", Locale.CHINA).format(Date(birthDate))

/**
 * 宝宝档案表单：名称 / 性别 / 生日 / 头像。
 * 引导页与「宝宝档案」编辑弹窗共用。
 */
@Composable
fun BabyProfileForm(
    initial: Child?,
    onSave: (nickname: String, gender: String, birthDate: Long, avatarPath: String?) -> Unit,
    onDelete: (() -> Unit)? = null,
    saveLabel: String = "保存"
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var nickname by remember { mutableStateOf(initial?.nickname ?: "") }
    var gender by remember {
        mutableStateOf(if (initial?.gender == "男" || initial?.gender == "女") initial.gender else "")
    }
    var birthDate by remember { mutableLongStateOf(initial?.birthDate ?: System.currentTimeMillis()) }
    var avatarPath by remember { mutableStateOf(initial?.avatarPath) }

    // 头像：走系统相册（ACTION_PICK），避免落到「文件管理」
    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            val path = saveAvatarToAppStorage(context, uri)
            if (path != null) {
                avatarPath = path
            } else {
                Toast.makeText(context, "头像保存失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        // ---------- 头像 ----------
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(PeachPinkLight)
                    .clickable {
                        try {
                            avatarPicker.launch(
                                com.example.xiaoouou.util.GalleryHelper.pickSingleImage(context)
                            )
                        } catch (t: Throwable) {
                            Toast.makeText(context, "无法打开相册", Toast.LENGTH_SHORT).show()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (!avatarPath.isNullOrBlank()) {
                    AsyncImage(
                        model = File(avatarPath!!),
                        contentDescription = "宝宝头像",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Face,
                        contentDescription = "选择头像",
                        tint = PeachPinkDeep,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("头像", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (avatarPath.isNullOrBlank()) "点左侧圆圈从相册选一张" else "已设置专属头像",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = nickname,
            onValueChange = { nickname = it },
            label = { Text("宝宝名称") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        Text("性别", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("男", "女").forEach { g ->
                FilterChip(
                    selected = gender == g,
                    onClick = { gender = g },
                    label = { Text("${g}宝宝") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PeachPinkLight
                    )
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text("出生日期", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    DateTimePickerHelper.pickDate(context, birthDate) { birthDate = it }
                },
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatBirth(birthDate), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    DateUtils.calculateAge(birthDate),
                    style = MaterialTheme.typography.labelMedium,
                    color = PeachPinkDeep
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                if (nickname.trim().isEmpty()) {
                    Toast.makeText(context, "请填写宝宝名称", Toast.LENGTH_SHORT).show()
                } else if (gender.isEmpty()) {
                    Toast.makeText(context, "请选择性别", Toast.LENGTH_SHORT).show()
                } else {
                    onSave(nickname.trim(), gender, birthDate, avatarPath)
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
        ) { Text(saveLabel, fontWeight = FontWeight.Bold) }

        if (onDelete != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text("删除这个宝宝", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/**
 * 首次使用时的引导页：没有任何宝宝资料时挡住主界面，先让爸妈填资料。
 */
@Composable
fun OnboardingScreen(
    child: Child?,
    onSave: (nickname: String, gender: String, birthDate: Long, avatarPath: String?) -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(PageBackground)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "欢迎使用小欧欧",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PeachPinkDeep
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "先填一下宝宝资料，之后所有记录都会记在 ta 名下",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(18.dp))
                BabyProfileForm(
                    initial = child,
                    onSave = onSave,
                    saveLabel = "开始使用"
                )
            }
        }
    }
}
