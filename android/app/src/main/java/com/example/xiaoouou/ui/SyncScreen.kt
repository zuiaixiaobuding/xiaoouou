// 文件路径：app/src/main/java/com/example/xiaoouou/ui/SyncScreen.kt
package com.example.xiaoouou.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xiaoouou.sync.SyncContent
import com.example.xiaoouou.sync.SyncDevice
import com.example.xiaoouou.sync.SyncProgress
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PageBackground
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight

/**
 * 局域网同步页。
 *
 * 权限说明页在系统弹窗之前显示，避免用户不知道为什么突然要定位权限。
 */
@Composable
fun SyncScreen(viewModel: SyncViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val devices by viewModel.devices.collectAsState()
    val lastSyncAt by viewModel.lastSyncAt.collectAsState()
    val synchronizing by viewModel.synchronizing.collectAsState()
    val content by viewModel.content.collectAsState()
    val progress by viewModel.progress.collectAsState()
    // 相对时间自动刷新（含从后台回来）
    val now = com.example.xiaoouou.ui.util.rememberNowTicker()

    var permissionAsked by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.start()
        } else {
            permissionAsked = true
        }
    }

    // 进入页面时先判权限/WiFi
    LaunchedEffect(Unit) { viewModel.start() }

    // 页面退出：撤掉页面上的监听；App 还在前台就继续挂着自动同步提醒
    DisposableEffect(Unit) {
        onDispose { viewModel.leaveScreen() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = PeachPinkDeep)
            }
            Text(
                "局域网快速同步",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.refresh() }) {
                Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = PeachPinkDeep)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            when (val s = state) {
                is SyncUiState.NoLocationPermission -> PermissionRationale(
                    permanentlyDenied = permissionAsked,
                    onOpenSettings = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    },
                    onRequest = {
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                )

                is SyncUiState.NoWifi -> InfoCard(
                    "未连接 WiFi，请先连接",
                    "两台手机需要连同一个 WiFi 才能互相发现。"
                )

                else -> {
                    StatusCard(
                        state = s,
                        ssid = viewModel.currentSsid(),
                        deviceCount = devices.size,
                        progress = progress
                    )
                    Spacer(Modifier.height(12.dp))
                    ContentCard(
                        selected = content,
                        enabled = !synchronizing,
                        onToggle = { key, on -> viewModel.toggleContent(key, on) },
                        onAll = { on -> viewModel.setAllContent(on) }
                    )
                    Spacer(Modifier.height(12.dp))
                    if (devices.isNotEmpty()) {
                        Text(
                            "附近的设备",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        devices.values.forEach { device ->
                            DeviceRow(
                                device = device,
                                enabled = !synchronizing,
                                onSync = { viewModel.syncWith(device) }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    if (s is SyncUiState.Error) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.refresh() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PeachPink,
                                contentColor = Color.White
                            )
                        ) { Text("重试") }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "上次同步：${relative(lastSyncAt, now)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusCard(
    state: SyncUiState,
    ssid: String?,
    deviceCount: Int,
    progress: SyncProgress = SyncProgress(0, "")
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (state) {
                    is SyncUiState.Syncing -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PeachPinkDeep
                    )
                    is SyncUiState.Searching -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PeachPinkDeep
                    )
                    else -> Icon(
                        Icons.Default.Wifi,
                        contentDescription = null,
                        tint = PeachPinkDeep,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    when (state) {
                        is SyncUiState.Searching -> "正在搜索附近设备..."
                        is SyncUiState.DeviceFound -> "已发现 ${state.devices.size} 台设备"
                        is SyncUiState.Syncing -> "正在同步…"
                        is SyncUiState.Success -> buildString {
                            append("同步完成，新增 ${state.newCount} 条记录")
                            if (state.mediaCount > 0) append("，收到 ${state.mediaCount} 个图片/视频")
                        }
                        is SyncUiState.Error -> "出错了"
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // 同步中：进度条 + 当前在做哪一步 + 已传/总量
            if (state is SyncUiState.Syncing) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress.percent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = PeachPinkDeep,
                    trackColor = PeachPinkLight
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "${progress.label}${if (progress.detail.isNotBlank()) " · ${progress.detail}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${progress.percent}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PeachPinkDeep
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "已连接 WiFi：${ssid ?: "未知"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state is SyncUiState.Error) {
                Spacer(Modifier.height(8.dp))
                Text(
                    state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB4544A)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "按字段合并：同一字段两边都改过时，版本号大的那条赢，不整条覆盖；删除也会同步过去。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 勾选这次要同步哪些内容，选择会记住。 */
@Composable
private fun ContentCard(
    selected: Set<String>,
    enabled: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onAll: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "同步内容",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onAll(selected.size < SyncContent.ALL.size) },
                    enabled = enabled
                ) {
                    Text(
                        if (selected.size < SyncContent.ALL.size) "全选" else "全不选",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Text(
                "没勾的不会发给对方，也不会收到（对方按自己的勾选发）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            // 8 项排两列，避免一长串把页面撑太长
            SyncContent.OPTIONS.chunked(2).forEach { rowItems ->
                Row(Modifier.fillMaxWidth()) {
                    rowItems.forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = enabled) {
                                    onToggle(key, key !in selected)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = key in selected,
                                onCheckedChange = { onToggle(key, it) },
                                enabled = enabled
                            )
                            Text(
                                label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(device: SyncDevice, enabled: Boolean, onSync: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(36.dp).background(PeachPinkLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Wifi,
                    contentDescription = null,
                    tint = PeachPinkDeep,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    device.serviceName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${device.host}:${device.port}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onSync,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PeachPink,
                    contentColor = Color.White
                )
            ) { Text("同步", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun PermissionRationale(
    permanentlyDenied: Boolean,
    onOpenSettings: () -> Unit,
    onRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                "需要位置权限",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "用于发现同一 WiFi 下的其他小欧欧设备。\n" +
                    "小欧欧不会收集、不会上传你的任何位置信息，" +
                    "这是 Android 系统对局域网设备发现的强制要求。" +
                    if (permanentlyDenied) "\n\n请在系统设置中手动开启。" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = if (permanentlyDenied) onOpenSettings else onRequest,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PeachPink,
                    contentColor = Color.White
                )
            ) { Text(if (permanentlyDenied) "去设置" else "去开启") }
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 刚刚 / X 分钟前 / X 小时前 / X 天前 */
private fun relative(ts: Long, now: Long = System.currentTimeMillis()): String {
    if (ts <= 0L) return "还没有同步过"
    val diff = now - ts
    if (diff < 0) return "刚刚"
    val min = diff / 60_000
    return when {
        min < 1 -> "刚刚"
        min < 60 -> "$min 分钟前"
        min < 60 * 24 -> "${min / 60} 小时前"
        else -> "${min / (60 * 24)} 天前"
    }
}
