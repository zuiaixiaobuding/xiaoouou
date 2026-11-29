package com.example.xiaoouou.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val NAV_LEFT = listOf(
    NavItem("home", "首页", Icons.Default.Home),
    NavItem("history", "时间轴", Icons.Default.History)
)

private val NAV_RIGHT = listOf(
    NavItem("diary", "日记", Icons.Default.Edit),
    NavItem("settings", "设置", Icons.Default.Settings)
)

/**
 * 底部导航：中间是一个突出的大号圆形「记录」按钮（仿闲鱼发布键），
 * 左右各两个普通 tab（首页/时间轴 · 日记/设置），整体浮在页面之上。
 *
 * 「提醒」收进首页右上角铃铛，「知识」收进设置页，不再占用底部位置。
 * 中间大按钮的行为随当前页面变化：
 * 日记页 → 新建日记；其他页 → 跳到记录页。
 */
@Composable
fun XiaoOuBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    onFabClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardSurface)
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NAV_LEFT.forEach { item ->
                NavTab(item, currentRoute == item.route, Modifier.weight(1f)) {
                    onNavigate(item.route)
                }
            }
            // 给中间大按钮留出空间
            Box(modifier = Modifier.weight(1f).height(52.dp))
            NAV_RIGHT.forEach { item ->
                NavTab(item, currentRoute == item.route, Modifier.weight(1f)) {
                    onNavigate(item.route)
                }
            }
        }

        // 中央大按钮：渐变大圆，向上突出。
        // 设置页 / 知识页没有「新增」语义，记录页已经身处记录界面，
        // 这三种情况隐藏它，避免挡住下面的卡片与「补记」按钮。
        val showFab = currentRoute != "settings" &&
            currentRoute != "knowledge" &&
            currentRoute != "record"
        if (showFab) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-34).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val scale by animateFloatAsState(
                    targetValue = if (currentRoute == "record") 0.94f else 1f,
                    label = "recordFabScale"
                )
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .scale(scale)
                        .shadow(12.dp, CircleShape)
                        .background(
                            Brush.verticalGradient(listOf(PeachPink, PeachPinkDeep)),
                            CircleShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onFabClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "添加",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        } else {
            // 隐藏按钮时仍然保留中间留白，让左右 tab 位置不跳动
            Box(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NavTab(item: NavItem, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (selected) PeachPinkDeep else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PeachPinkDeep else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(width = if (selected) 16.dp else 0.dp, height = 3.dp)
                .background(if (selected) PeachPinkLight else Color.Transparent, CircleShape)
        )
    }
}
