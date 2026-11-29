package com.example.xiaoouou.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.xiaoouou.data.entity.DiaryEntry
import com.example.xiaoouou.util.CameraHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

private const val TAG = "DiaryScreen"

private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "avi", "mkv", "webm", "3gp", "mpg", "mpeg")
private val PLACEHOLDER_COLOR = Color(0xFFE6E6E6)

/** 判断是不是视频；全屏查看器也用它决定「看图」还是「播放」。 */
internal fun isVideo(path: String): Boolean {
    return path.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS
}

/**
 * 安全解析 mediaPaths：null / 空串 / 连续分隔符 / 空白片段 全部过滤，
 * 绝不返回含空字符串的列表。
 */
private fun parseMediaPaths(raw: String?): List<String> {
    if (raw == null || raw.isBlank()) return emptyList()
    return try {
        raw.split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { it != "null" }
    } catch (e: Exception) {
        Log.e(TAG, "parseMediaPaths failed", e)
        emptyList()
    }
}

/** 本地路径存在性检查；content:// 交给 Coil 处理。 */
private fun isReadablePath(path: String): Boolean {
    if (path.isBlank()) return false
    if (path.startsWith("content://") || path.startsWith("file://")) return true
    return try {
        File(path).exists()
    } catch (e: Exception) {
        Log.w(TAG, "path check failed: $path", e)
        false
    }
}

@Composable
fun DiaryScreen(
    viewModel: DiaryViewModel,
    openEditorSignal: Int = 0,
    onSignalHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val entries = viewModel.allEntries.collectAsState().value
    var editorOpen by remember { mutableStateOf(false) }

    // 全屏查看的「所有日记媒体」拍平成一条链：
    // 这样左右滑到头就能自然切到上一条 / 下一条日记，而不是在同一条里打转
    val mediaPages = remember(entries) {
        entries.flatMap { e ->
            parseMediaPaths(e.mediaPaths).map { p -> MediaPage(p, e.id, e.timestamp) }
        }
    }
    // 每条日记的第一张在整条链里的下标
    val entryStartIndex = remember(entries) {
        val map = HashMap<Long, Int>()
        var cursor = 0
        entries.forEach { e ->
            map[e.id] = cursor
            cursor += parseMediaPaths(e.mediaPaths).size
        }
        map
    }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }

    // 底部大加号触发：打开写日记弹窗。处理完立即把信号清零，
    // 否则从别的页面切回来时会再次自动弹窗。
    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editorOpen = true
            onSignalHandled()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "成长日记",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "记录宝宝的每个第一次",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = { editorOpen = true },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("写日记", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (editorOpen) {
            DiaryEditorDialog(viewModel, context, onClose = { editorOpen = false })
        } else if (entries.isEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "还没有日记\n点底部大号「+」写下第一条",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth()) {
                items(entries) { entry ->
                    DiaryCard(
                        entry = entry,
                        viewModel = viewModel,
                        context = context,
                        onOpenMedia = { localIndex ->
                            viewerIndex = (entryStartIndex[entry.id] ?: 0) + localIndex
                        }
                    )
                }
            }
        }
    }

    viewerIndex?.let { index ->
        DiaryMediaViewer(
            pages = mediaPages,
            startIndex = index,
            onDismiss = { viewerIndex = null }
        )
    }
}

/**
 * 日记编辑器 Dialog。
 *
 * 支持三种素材来源：拍照（TakePicture）、录像（TakeVideo）、相册/文件选择器。
 * 三者产出的都是 content URI 或本地 File，统一交给 saveDiary 复制到应用私有目录。
 */
@Composable
private fun DiaryEditorDialog(
    viewModel: DiaryViewModel,
    context: Context,
    existing: DiaryEntry? = null,
    onClose: () -> Unit
) {
    var text by remember { mutableStateOf(existing?.textContent?.trim().orEmpty()) }
    var selectedUris by remember {
        mutableStateOf(
            parseMediaPaths(existing?.mediaPaths).map { Uri.parse(it) }
        )
    }

    // 相册选择：优先系统图库（ACTION_PICK / GET_CONTENT），
    // 之前用 Photo Picker 在部分设备上会回退成「文件管理」，体验不对。
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data
        try {
            val clip = data?.clipData
            if (clip != null && clip.itemCount > 0) {
                val list = ArrayList<Uri>()
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { list.add(it) }
                }
                selectedUris = selectedUris + list
                Toast.makeText(context, "已从图库添加 ${list.size} 个素材", Toast.LENGTH_SHORT).show()
            } else {
                val single = data?.data
                if (single != null) {
                    selectedUris = selectedUris + single
                    Toast.makeText(context, "已从图库添加 1 个素材", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "gallery result failed", e)
            Toast.makeText(context, "读取所选素材失败", Toast.LENGTH_LONG).show()
        }
    }

    // 兜底文件选择器：部分定制系统没有标准图库时使用
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        try {
            selectedUris = selectedUris + uris.filter { it != null }
        } catch (e: Exception) {
            Log.e(TAG, "picker result handling failed", e)
            Toast.makeText(
                context,
                "打开相册失败: ${e.message ?: e.javaClass.simpleName}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // 相机运行中状态，防止连点重复拉起
    var cameraBusy by remember { mutableStateOf(false) }

    var launchPhotoAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraBusy = false
        if (granted) {
            launchPhotoAction?.invoke()
        } else {
            Toast.makeText(
                context,
                "未获得相机权限，无法拍照。可在系统设置中开启",
                Toast.LENGTH_LONG
            ).show()
        }
        launchPhotoAction = null
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // 关键：无论成功与否都要复位，否则「拍照/录像」按钮会永久禁用，
        // 导致用户拍完一张后无法继续拍第二张。
        cameraBusy = false
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val file = CameraHelper.resolvePhotoResult()
            if (file != null) {
                selectedUris = selectedUris + Uri.fromFile(file)
                Toast.makeText(context, "照片已添加，可继续拍摄", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "拍照未返回文件", Toast.LENGTH_SHORT).show()
            }
        } else {
            CameraHelper.clearPendingPhoto()
        }
    }

    val videoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // 同上：先复位 busy，保证可以连续录制。
        cameraBusy = false
        // 部分相机（含 AOSP 自带相机）在停止录像时会因 MediaStore 写入 NPE 崩溃，
        // 导致我们收到 RESULT_CANCELED，但视频其实已经完整落盘。
        // 因此不只看 resultCode，只要预创建文件有效就收录。
        val file = CameraHelper.resolveVideoResult()
        if (file != null) {
            selectedUris = selectedUris + Uri.fromFile(file)
            Toast.makeText(context, "视频已添加，可继续拍摄", Toast.LENGTH_SHORT).show()
        } else if (result.resultCode != android.app.Activity.RESULT_OK) {
            Toast.makeText(context, "录像已取消", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "录像未返回文件", Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing == null) "写日记" else "编辑日记") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("日记内容") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CaptureButton(
                        icon = Icons.Default.PhotoCamera,
                        label = "拍照",
                        enabled = !cameraBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        val doLaunch = {
                            val built = CameraHelper.buildPhotoIntent(context)
                            if (built == null) {
                                Toast.makeText(context, "无法创建照片文件", Toast.LENGTH_LONG).show()
                            } else {
                                cameraBusy = true
                                launchSafely(photoLauncher, built.first, context, "相机") {
                                    cameraBusy = false
                                }
                            }
                        }
                        if (ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.CAMERA
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            doLaunch()
                        } else {
                            launchPhotoAction = doLaunch
                            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    }
                    CaptureButton(
                        icon = Icons.Default.Videocam,
                        label = "录像",
                        enabled = !cameraBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        val doLaunch = {
                            val built = CameraHelper.buildVideoIntent(context)
                            if (built == null) {
                                Toast.makeText(context, "无法创建视频文件", Toast.LENGTH_LONG).show()
                            } else {
                                cameraBusy = true
                                launchSafely(videoLauncher, built.first, context, "录像") {
                                    cameraBusy = false
                                }
                            }
                        }
                        if (ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.CAMERA
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            doLaunch()
                        } else {
                            launchPhotoAction = doLaunch
                            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    }
                    CaptureButton(
                        icon = Icons.Default.PhotoLibrary,
                        label = "图库",
                        modifier = Modifier.weight(1f)
                    ) {
                        // 打开系统相册；不可用时回退到文件选择器
                        try {
                            galleryLauncher.launch(
                                com.example.xiaoouou.util.GalleryHelper.pickMultipleMedia(
                                    context,
                                    includeVideo = true
                                )
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "gallery unavailable, fallback", e)
                            safeLaunch(picker, context)
                        }
                    }
                }

                if (selectedUris.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "已添加 ${selectedUris.size} 个素材（最多 9 个）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedUris.isNotEmpty()) {
                            Text(
                                "清空",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { selectedUris = emptyList() }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // 九宫格预览：3 列等宽方格，点右上角 × 可单独移除
                    EditorMediaGrid(
                        uris = selectedUris,
                        context = context,
                        onRemove = { idx -> selectedUris = selectedUris.filterIndexed { i, _ -> i != idx } }
                    )
                    if (selectedUris.size < 9) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "可继续拍照/录像/选图，最多 9 个",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (text.isBlank() && selectedUris.isEmpty()) {
                    Toast.makeText(context, "日记不能为空", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        if (existing == null) {
                            viewModel.saveDiary(text, selectedUris, context)
                        } else {
                            viewModel.updateDiary(existing, text, selectedUris, context)
                        }
                        onClose()
                    } catch (e: Exception) {
                        Log.e(TAG, "saveDiary threw", e)
                        Toast.makeText(
                            context,
                            "保存失败: ${e.message ?: e.javaClass.simpleName}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }) { Text(if (existing == null) "保存" else "更新") }
        },
        dismissButton = {
            OutlinedButton(onClick = onClose) { Text("取消") }
        }
    )
}

@Composable
private fun CaptureButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

private fun launchSafely(
    launcher: ActivityResultLauncher<Intent>,
    intent: Intent,
    context: Context,
    what: String,
    onFailure: () -> Unit = {}
) {
    try {
        launcher.launch(intent)
    } catch (e: Exception) {
        Log.e(TAG, "launch $what failed", e)
        CameraHelper.clearPending()
        onFailure()
        Toast.makeText(
            context,
            "打开${what}失败: ${e.message ?: e.javaClass.simpleName}",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun safeLaunch(picker: ActivityResultLauncher<String>, context: Context) {
    try {
        picker.launch("*/*")
    } catch (e: Exception) {
        Log.e(TAG, "launcher.launch failed", e)
        Toast.makeText(
            context,
            "打开相册失败: ${e.message ?: e.javaClass.simpleName}",
            Toast.LENGTH_LONG
        ).show()
    }
}

@Composable
private fun DiaryCard(
    entry: DiaryEntry,
    viewModel: DiaryViewModel,
    context: Context,
    onOpenMedia: (Int) -> Unit = {}
) {
    val media = parseMediaPaths(entry.mediaPaths)
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                formatDiaryTime(entry.timestamp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val text = entry.textContent?.trim().orEmpty()
            if (text.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            if (media.isNotEmpty()) {
                MediaGrid(media, context) { index -> onOpenMedia(index) }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { editing = true }) {
                    Icon(Icons.Default.Edit, "编辑", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Default.Delete, "删除", modifier = Modifier.size(20.dp))
                }
                OutlinedButton(onClick = {
                    try {
                        viewModel.shareDiary(context, entry)
                    } catch (e: Exception) {
                        Log.e(TAG, "shareDiary threw", e)
                        Toast.makeText(
                            context,
                            "分享失败: ${e.message ?: e.javaClass.simpleName}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }) {
                    Icon(Icons.Default.Share, "分享")
                    Text("分享")
                }
            }
        }
    }

    if (editing) {
        DiaryEditorDialog(
            viewModel = viewModel,
            context = context,
            existing = entry,
            onClose = { editing = false }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除日记") },
            text = { Text("确定删除这条日记吗？删除后不可恢复。") },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    viewModel.deleteDiary(entry, context)
                }) { Text("删除") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
}

private fun formatDiaryTime(timestamp: Long): String {
    return SimpleDateFormat("yyyy年MM月dd日 HH:mm").format(Date(timestamp))
}

/** 读取图片原始宽高比（宽/高），读不到返回 null。 */
private fun imageAspectRatio(path: String, context: Context): Float? {
    return try {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (path.startsWith("content://") || path.startsWith("file://")) {
            context.contentResolver.openInputStream(android.net.Uri.parse(path))?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, opts)
            }
        } else {
            android.graphics.BitmapFactory.decodeFile(path, opts)
        }
        if (opts.outWidth > 0 && opts.outHeight > 0) {
            opts.outWidth.toFloat() / opts.outHeight.toFloat()
        } else null
    } catch (t: Throwable) {
        null
    }
}

@Composable
private fun MediaGrid(
    media: List<String>,
    context: Context,
    onOpen: (Int) -> Unit = {}
) {
    Spacer(Modifier.height(8.dp))

    // 屏宽的 3/4 是单图的最大高度，超过就等比缩小，不裁切
    val maxSingleHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp * 0.75f

    if (media.size == 1) {
        val aspect = remember(media[0]) { imageAspectRatio(media[0], context) }
        val width = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
        val destHeight = if (aspect != null && aspect > 0f) {
            (width / aspect).coerceAtMost(maxSingleHeight)
        } else {
            maxSingleHeight
        }
        MediaImage(
            path = media[0],
            context = context,
            modifier = Modifier
                .fillMaxWidth()
                .height(destHeight)
                .clip(RoundedCornerShape(8.dp))
                // 点一下进全屏：图片可放大、视频直接播放
                .clickable { onOpen(0) },
            // Fit：整张图完整显示，横图不会被裁掉左右
            contentScale = ContentScale.Fit
        )
        return
    }

    // 两张横图：并排放，格子用 4:3，避免把画面裁成方块
    val aspects = remember(media) { media.map { imageAspectRatio(it, context) } }
    val allLandscape = aspects.isNotEmpty() && aspects.all { (it ?: 1f) >= 1.2f }
    val cellRatio = if (media.size == 2 && allLandscape) 4f / 3f else 1f

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var index = 0
        media.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowItems.forEach { path ->
                    val i = index++
                    MediaImage(
                        path = path,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(cellRatio)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpen(i) },
                        contentScale = ContentScale.Fit
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 编辑器内的九宫格：3 列等宽方格，每格右上角可单独移除。
 */
@Composable
private fun EditorMediaGrid(
    uris: List<Uri>,
    context: Context,
    onRemove: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        uris.chunked(3).forEachIndexed { rowIdx, rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowItems.forEachIndexed { colIdx, uri ->
                    val index = rowIdx * 3 + colIdx
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        MediaImage(
                            path = uri.toString(),
                            context = context,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable { onRemove(index) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "移除",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MediaImage(
    path: String,
    context: Context,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    // 防呆：空字符串 / 不可读路径 一律不渲染，避免 Coil 崩溃
    if (path.isBlank() || !isReadablePath(path)) {
        MediaPlaceholder(modifier)
        return
    }

    var failed by remember(path) { mutableStateOf(false) }
    val request = remember(path, context) {
        try {
            buildMediaRequest(path, context)
        } catch (e: Exception) {
            Log.e(TAG, "buildMediaRequest failed for $path", e)
            null
        }
    }

    if (request == null || failed) {
        MediaPlaceholder(modifier)
        return
    }

    val video = isVideo(path)
    Box(modifier) {
        // 底色占位，Coil 加载/失败都不会崩溃
        Box(Modifier.fillMaxSize().background(PLACEHOLDER_COLOR))
        AsyncImage(
            model = request,
            contentDescription = "日记媒体",
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
            onError = { state ->
                Log.e(TAG, "Coil load failed for $path: ${state.result}")
                failed = true
            }
        )
        if (video) {
            Icon(
                Icons.Default.PlayArrow,
                "视频",
                Modifier.align(Alignment.Center),
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun MediaPlaceholder(modifier: Modifier) {
    Box(
        modifier = modifier.background(PLACEHOLDER_COLOR),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "媒体不可用",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun buildMediaRequest(path: String, context: Context): ImageRequest {
    val uri = Uri.parse(path)
    return if (isVideo(path)) {
        ImageRequest.Builder(context)
            .data(uri)
            .decoderFactory(VideoFrameDecoder.Factory())
            .videoFrameMillis(1000L)
            .allowHardware(false)
            .build()
    } else {
        ImageRequest.Builder(context)
            .data(uri)
            .allowHardware(false)
            .build()
    }
}
