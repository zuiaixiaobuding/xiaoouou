// 文件路径：app/src/main/java/com/example/xiaoouou/ui/HomeCustomizeScreen.kt
package com.example.xiaoouou.ui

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PageBackground
import com.example.xiaoouou.ui.theme.PeachPinkDeep

/**
 * 首页自定义：决定汇总卡显示哪几项、快捷入口放哪几个。
 *
 * 每台手机的使用习惯差别很大：有人只瓶喂、有人不记睡眠，
 * 所以首页不做固定布局。
 */
@Composable
fun HomeCustomizeScreen(viewModel: HomeViewModel, onBack: () -> Unit) {
    val metrics by viewModel.homeMetrics.collectAsState()
    val shortcuts by viewModel.homeShortcuts.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
                "首页自定义",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { viewModel.resetHomeLayout() }) {
                Text("恢复默认", color = PeachPinkDeep)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            GroupTitle("今日汇总显示哪几项")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    ToggleRow("瓶喂/配方奶量", metrics.contains("bottle")) {
                        viewModel.toggleMetric("bottle", it)
                    }
                    ToggleRow("亲喂时长", metrics.contains("breast")) {
                        viewModel.toggleMetric("breast", it)
                    }
                    ToggleRow("今日挤奶", metrics.contains("pump")) {
                        viewModel.toggleMetric("pump", it)
                    }
                    ToggleRow("今日睡眠", metrics.contains("sleep")) {
                        viewModel.toggleMetric("sleep", it)
                    }
                    ToggleRow("今日尿布", metrics.contains("diaper")) {
                        viewModel.toggleMetric("diaper", it)
                    }
                }
            }
            Text(
                "不用的项目可以关掉，卡片会自动收紧，不会留空位。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )

            Spacer(Modifier.height(18.dp))
            GroupTitle("首页放哪些快捷入口")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    ToggleRow("亲喂", shortcuts.contains("nurse")) {
                        viewModel.toggleShortcut("nurse", it)
                    }
                    ToggleRow("瓶喂", shortcuts.contains("bottle")) {
                        viewModel.toggleShortcut("bottle", it)
                    }
                    ToggleRow("挤奶", shortcuts.contains("pump")) {
                        viewModel.toggleShortcut("pump", it)
                    }
                    ToggleRow("睡眠", shortcuts.contains("sleep")) {
                        viewModel.toggleShortcut("sleep", it)
                    }
                    ToggleRow("便便", shortcuts.contains("diaper")) {
                        viewModel.toggleShortcut("diaper", it)
                    }
                    ToggleRow("局域网同步", shortcuts.contains("sync")) {
                        viewModel.toggleShortcut("sync", it)
                    }
                }
            }
            Text(
                "打开「局域网同步」后，首页会多一条入口，点一下就能进同步页，不用再翻设置。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp)
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    if (checked) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (checked) "✓" else "",
                style = MaterialTheme.typography.labelMedium,
                color = PeachPinkDeep
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
