// 文件路径：app/src/main/java/com/example/xiaoouou/ui/picker/PickerColumn.kt
package com.example.xiaoouou.ui.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlin.math.abs
import kotlin.math.roundToInt

/** 单行高度 */
val PickerItemHeight = 48.dp

/** 可见行数（选中项上下各 2 行） */
private const val VISIBLE_ROWS = 5

/** 组件总高 = 5 行 × 48dp */
val PickerTotalHeight = PickerItemHeight * VISIBLE_ROWS

/**
 * 通用单列滚轮。
 *
 * 循环滚动用「无限索引 + 取模」：列表长度取 Int.MAX_VALUE，渲染时 index % items.size，
 * 不做「列表复制三份」，因此上下都能无限滚，永远不会在边界停住。
 */
@Composable
fun <T> PickerColumn(
    items: List<T>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    itemToString: (T) -> String,
    loop: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val state = rememberLazyListState()
    val itemHeightPx = with(LocalDensity.current) { PickerItemHeight.toPx() }
    val padPx = with(LocalDensity.current) { ((PickerTotalHeight - PickerItemHeight) / 2) }

    // 颜色跟随主题：选中项用主题主色，未选中用次要文字色，遮罩用卡片底色
    val selectedColor = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val normalColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    val veilColor = androidx.compose.material3.MaterialTheme.colorScheme.surface

    // 只初始化一次，避免重复跳转
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!initialized) {
            initialized = true
            if (loop) {
                val middle = Int.MAX_VALUE / 2
                // 对齐到 items.size 的整数倍，保证取模后正好是 selectedIndex
                val target = middle - (middle % items.size) + selectedIndex.coerceIn(0, items.size - 1)
                state.scrollToItem(target)
            } else {
                state.scrollToItem(selectedIndex.coerceIn(0, items.lastIndex))
            }
        }
    }

    // 当前居中的行：firstVisibleItemIndex 加上「滚过大半行」的进位
    val centeredIndex by remember {
        derivedStateOf {
            val offset = state.firstVisibleItemScrollOffset
            val extra = if (offset > itemHeightPx / 2f) 1 else 0
            state.firstVisibleItemIndex + extra
        }
    }

    // 居中的下标变化时回调真实下标
    LaunchedEffect(loop, items.size) {
        snapshotFlow { centeredIndex }
            .distinctUntilChanged()
            .collect { idx ->
                val real = if (loop) ((idx % items.size) + items.size) % items.size
                else idx.coerceIn(0, items.lastIndex)
                onSelectedChange(real)
            }
    }

    // 外部改值（例如点快捷按钮）时，滚到对应项
    LaunchedEffect(selectedIndex, initialized) {
        if (!initialized) return@LaunchedEffect
        val current = centeredIndex
        val currentReal = if (loop) ((current % items.size) + items.size) % items.size
        else current
        if (currentReal == selectedIndex) return@LaunchedEffect
        val target = if (loop) {
            // 就近找一个模相等的索引，避免整圈滚动
            val base = current - (current % items.size) + selectedIndex
            if (abs(base - current) > items.size / 2 &&
                current + items.size - (current % items.size) + selectedIndex - current < items.size
            ) {
                base
            } else {
                base
            }
        } else {
            selectedIndex.coerceIn(0, items.lastIndex)
        }
        state.animateScrollToItem(target)
    }

    // 手指离开后确认停在整行上（配合 snapFlingBehavior 双保险）
    LaunchedEffect(Unit) {
        snapshotFlow { state.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                val offset = state.firstVisibleItemScrollOffset
                if (offset != 0) {
                    val target = state.firstVisibleItemIndex + if (offset > itemHeightPx / 2f) 1 else 0
                    state.animateScrollToItem(target)
                }
            }
    }

    Box(
        modifier = modifier
            .height(PickerTotalHeight)
    ) {
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
            contentPadding = PaddingValues(top = padPx, bottom = padPx),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            val count = if (loop) Int.MAX_VALUE else items.size
            items(count) { index ->
                val real = if (loop) ((index % items.size) + items.size) % items.size else index
                val distance = abs(index - centeredIndex)
                // 距离中心越远，字号越小、颜色越淡，做插值过渡
                val t = (1f - (distance.toFloat() / 2f)).coerceIn(0f, 1f)
                Text(
                    text = itemToString(items[real]),
                    fontSize = (18f + 6f * t).sp,
                    fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Normal,
                    color = lerpColor(normalColor, selectedColor, t),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PickerItemHeight)
                )
            }
        }

        // 上下渐变遮罩，让边缘项淡出（底色跟随主题，深色模式也自然）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(veilColor.copy(alpha = 0.95f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, veilColor.copy(alpha = 0.95f))
                    )
                )
        )
    }
}

/** 颜色线性插值，避免选中态生硬跳变。 */
private fun lerpColor(start: Color, end: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f
    )
}

/** 供外部把「当前值」换算成滚动目标用。 */
fun currentRowOffset(offsetPx: Int, itemHeightPx: Int): Int =
    (offsetPx.toFloat() / itemHeightPx).roundToInt()
