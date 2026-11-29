package com.example.xiaoouou.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.domain.KnowledgeItem
import com.example.xiaoouou.domain.KnowledgeRepository

@Composable
fun KnowledgeScreen(repository: KnowledgeRepository = KnowledgeRepository()) {
    var query by remember { mutableStateOf("") }
    var openItem by remember { mutableStateOf<KnowledgeItem?>(null) }
    val results = repository.search(query)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // 免责声明放在最显眼的位置：用警示色卡片，而不是一行灰色小字
        DisclaimerBanner()
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜索症状或关键词") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        EmergencyBanner(query)
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn {
            items(results) { item ->
                KnowledgeCard(item, onClick = { openItem = item })
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    val selected = openItem
    if (selected != null) {
        AlertDialog(
            onDismissRequest = { openItem = null },
            title = { Text(selected.title, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    Text(selected.content, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(16.dp))

                    // 权威来源标注，让用户能判断内容可信度
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "内容来源",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = selected.source.ifBlank { "未标注来源，请谨慎参考" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    // 免责提示：整块高亮，确保用户不会忽略
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Row {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "以上仅为科普建议，不能作为诊断或用药依据。" +
                                    "宝宝出现异常请第一时间就医，以医生面诊结果为准。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            },
            // 必须用 TextButton + onClick：之前只放了一个 Text，没有点击事件，
            // 所以点「关闭」没有任何反应。
            confirmButton = {
                TextButton(onClick = { openItem = null }) {
                    Text("关闭")
                }
            }
        )
    }
}

/**
 * 顶部免责提示条。
 *
 * 知识库条目是科普共识摘要，不能替代医生面诊；
 * 这里用警示色整块展示，避免用户把建议当成诊断结论。
 */
@Composable
private fun DisclaimerBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    "以下内容仅为建议，不能作为医学结论",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "宝宝有任何异常，请第一时间就医，以医生面诊与检查结果为准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
fun EmergencyBanner(query: String) {    if (!KnowledgeRepository().matchesEmergencyKeywords(query)) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.error)
            .padding(16.dp)
    ) {
        Text(
            text = "该症状建议及时就医",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onError
        )
    }
}

@Composable
private fun KnowledgeCard(item: KnowledgeItem, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.isEmergency) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.error, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
