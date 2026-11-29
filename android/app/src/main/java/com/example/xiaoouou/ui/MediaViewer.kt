package com.example.xiaoouou.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全屏查看里的一页：一条日记里的一张图或一个视频。
 *
 * [entryId] 和 [timestamp] 用来在切换时显示「这是哪条日记」，
 * 左右滑动可以一直划过所有日记的媒体，而不是只在自己的这条里打转。
 */
data class MediaPage(
    val path: String,
    val entryId: Long,
    val timestamp: Long
)

/**
 * 日记媒体的全屏查看 / 播放，交互参照微信：
 *
 * - 图片：双指缩放、双击放大/还原；放大后拖动看局部
 * - **下拉关闭**：1 倍时往下拖，图像跟着手走，松开超过阈值就退出
 * - 左右滑动：先在本条日记的媒体间切换，滑到头继续切到上一条 / 下一条日记
 * - 视频：像微信一样铺满屏幕、控制条浮在画面底部，进页面就播
 */
@Composable
fun DiaryMediaViewer(
    pages: List<MediaPage>,
    startIndex: Int,
    onDismiss: () -> Unit
) {
    if (pages.isEmpty()) return
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, pages.lastIndex)
    ) { pages.size }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val item = pages[page]
                if (isVideo(item.path)) {
                    VideoPage(path = item.path)
                } else {
                    ZoomableImage(path = item.path, onDismiss = onDismiss)
                }
            }

            // 顶部：这是哪条日记 + 第几张
            val current = pages[pagerState.currentPage]
            Text(
                text = "${formatPageTime(current.timestamp)} · ${pagerState.currentPage + 1}/${pages.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            ) {
                Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
            }
        }
    }
}

private fun formatPageTime(ts: Long): String =
    SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(ts))

/**
 * 可缩放图片 + 下拉关闭。
 *
 * 手势按需消费：1 倍时横向拖动交给翻页、竖向拖动用来下拉关闭；
 * 放大以后才由图片接管拖动（此时拖是在看局部）。
 */
@Composable
private fun ZoomableImage(path: String, onDismiss: () -> Unit) {
    var scale by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    // 下拉关闭的位移：拖动时直接改，松手后回到 0（用 animate 补一段回弹）
    var dragY by remember(path) { mutableFloatStateOf(0f) }
    val animationScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissPx = with(density) { 110.dp.toPx() }
    val fadeRange = with(density) { 600.dp.toPx() }

    AsyncImage(
        model = fileOrUri(path),
        contentDescription = "查看大图",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y + dragY,
                // 往下拖的时候整张图淡一点，像微信那样「要退出去了」
                alpha = (1f - dragY / fadeRange).coerceIn(0.35f, 1f)
            )
            .pointerInput(path) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var verticalDrag = false
                    do {
                        val event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (zoomChange != 1f || scale > 1.02f) {
                            val next = (scale * zoomChange).coerceIn(1f, 5f)
                            scale = next
                            offset = if (next > 1.02f) offset + pan else Offset.Zero
                            event.changes.forEach { it.consume() }
                        } else {
                            if (!verticalDrag && abs(pan.y) > abs(pan.x) * 1.2f && abs(pan.y) > 2f) {
                                verticalDrag = true
                            }
                            if (verticalDrag) {
                                event.changes.forEach { it.consume() }
                                // 只允许往下拉
                                dragY = (dragY + pan.y).coerceAtLeast(0f)
                            }
                            // 横向：不消费，交给 HorizontalPager 翻页
                        }
                    } while (event.changes.any { it.pressed })

                    if (verticalDrag) {
                        if (dragY > dismissPx) {
                            onDismiss()
                        } else {
                            val from = dragY
                            animationScope.launch {
                                androidx.compose.animation.core.animate(
                                    initialValue = from,
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = 700f)
                                ) { value, _ -> dragY = value }
                            }
                        }
                    }
                }
            }
            .pointerInput(path) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.02f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
    )
}

/**
 * 视频：铺满屏幕、控制条浮在画面底部（参照微信的播放器）。
 *
 * 用 TextureView + MediaPlayer 而不是 VideoView：TextureView 是普通视图，
 * 渲染在当前窗口里，缩放/圆角都正常，也不会出现一块黑色 SurfaceView。
 */
@Composable
private fun VideoPage(path: String) {
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(path) { mutableStateOf(false) }
    var durationMs by remember(path) { mutableIntStateOf(0) }
    var positionMs by remember(path) { mutableIntStateOf(0) }
    var failed by remember(path) { mutableStateOf(false) }

    // 先量出视频本身的宽高比，再让播放器按这个比例占位：
    // 不用 Matrix 去「缩放画面」，就不会出现「贴在左上角 / 留一大片黑」的问题
    val aspect = rememberVideoAspect(path)

    LaunchedEffect(playing, player) {
        while (playing) {
            try {
                positionMs = player?.currentPosition ?: 0
            } catch (t: Throwable) {
                break
            }
            delay(300L)
        }
    }

    DisposableEffect(path) {
        onDispose {
            try {
                player?.stop()
            } catch (t: Throwable) {
                // 忽略
            }
            try {
                player?.release()
            } catch (t: Throwable) {
                // 忽略
            }
            player = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 等比缩放到可用区域内并居中（黑边填充，不变形）
        val videoWidth = if (aspect > 0f) minOf(maxWidth, maxHeight * aspect) else maxWidth
        val videoHeight = if (aspect > 0f) videoWidth / aspect else maxHeight

        androidx.compose.ui.viewinterop.AndroidView(
            modifier = Modifier
                .size(videoWidth, videoHeight)
                .align(Alignment.Center),
            factory = { ctx ->
                buildTextureView(
                    context = ctx,
                    path = path,
                    onPlayer = { mp -> player = mp },
                    onPrepared = { dur ->
                        durationMs = dur
                        playing = true
                    },
                    onCompleted = {
                        playing = false
                        positionMs = durationMs
                    },
                    onError = { failed = true; playing = false }
                )
            }
        )

        if (failed) {
            Text(
                "这个视频暂时播不了",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 底部渐变 + 控制条，浮在画面上，不额外占高度
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val mp = player ?: return@IconButton
                    try {
                        if (mp.isPlaying) {
                            mp.pause()
                            playing = false
                        } else {
                            if (positionMs >= durationMs - 200) mp.seekTo(0)
                            mp.start()
                            playing = true
                        }
                    } catch (t: Throwable) {
                        failed = true
                    }
                }
            ) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "暂停" else "播放",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Slider(
                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                onValueChange = { v ->
                    positionMs = v.toInt()
                    try {
                        player?.seekTo(positionMs)
                    } catch (t: Throwable) {
                        // 忽略
                    }
                },
                valueRange = 0f..(durationMs.toFloat().coerceAtLeast(1f)),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                )
            )
            Text(
                text = "${mmss(positionMs)} / ${mmss(durationMs)}",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 6.dp, end = 4.dp)
            )
        }
    }
}

private fun mmss(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.CHINA, "%02d:%02d", total / 60, total % 60)
}

/**
 * 读视频的宽高比（宽/高），读不到返回 0。
 *
 * 有些手机把竖屏视频「横着」存（720x1280 + 旋转 90°），
 * 这里顺手把旋转算进去，否则会按横屏铺开。
 */
@Composable
private fun rememberVideoAspect(path: String): Float {
    val context = LocalContext.current
    val aspect by produceState(0f, path) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, fileOrUri(path))
                    val w = mmr.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                    )?.toFloatOrNull() ?: 0f
                    val h = mmr.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                    )?.toFloatOrNull() ?: 0f
                    val rotation = mmr.extractMetadata(
                        android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                    )?.toIntOrNull() ?: 0
                    if (w <= 0f || h <= 0f) {
                        0f
                    } else if (rotation == 90 || rotation == 270) {
                        h / w
                    } else {
                        w / h
                    }
                } finally {
                    runCatching { mmr.release() }
                }
            }.getOrDefault(0f)
        }
    }
    return aspect
}

/** TextureView + MediaPlayer：prepare 完自动播，播放/暂停/进度由外部 Compose 控制。 */
private fun buildTextureView(
    context: Context,
    path: String,
    onPlayer: (MediaPlayer) -> Unit,
    onPrepared: (Int) -> Unit,
    onCompleted: () -> Unit,
    onError: () -> Unit
): TextureView {
    val view = TextureView(context)

    view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            val player = try {
                MediaPlayer()
            } catch (t: Throwable) {
                onError()
                return
            }
            onPlayer(player)
            player.setSurface(Surface(surface))
            player.setOnPreparedListener { p ->
                onPrepared(p.duration)
                try {
                    p.start()
                } catch (t: Throwable) {
                    onError()
                }
            }
            player.setOnCompletionListener { onCompleted() }
            player.setOnErrorListener { _, _, _ ->
                onError()
                true
            }
            try {
                player.setDataSource(context, fileOrUri(path))
                player.prepareAsync()
            } catch (t: Throwable) {
                onError()
            }
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
    }
    return view
}

/** 本机文件走 file://，content:// 原样交给播放器/Coil。 */
private fun fileOrUri(path: String): Uri =
    if (path.startsWith("content://") || path.startsWith("file://")) {
        Uri.parse(path)
    } else {
        Uri.fromFile(File(path))
    }
