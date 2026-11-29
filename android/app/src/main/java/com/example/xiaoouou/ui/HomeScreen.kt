package com.example.xiaoouou.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.util.rememberNowTicker
import com.example.xiaoouou.ui.theme.PageBackground
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight
import com.example.xiaoouou.ui.theme.PeachPinkTint
import com.example.xiaoouou.util.DateUtils

private val FEED_ICON_BG = Color(0xFFFFD6E0)
private val FEED_ICON_FG = Color(0xFFE0648A)
private val BOTTLE_ICON_BG = Color(0xFFD8E6FB)
private val BOTTLE_ICON_FG = Color(0xFF5B84C4)
private val SLEEP_ICON_BG = Color(0xFFD9EEE0)
private val SLEEP_ICON_FG = Color(0xFF4E9770)
private val DIAPER_ICON_BG = Color(0xFFFDEBC8)
private val DIAPER_ICON_FG = Color(0xFFBE8A3C)
private val PUMP_ICON_BG = Color(0xFFF5E1F0)
private val PUMP_ICON_FG = Color(0xFFB4639C)
private val SYNC_ICON_BG = Color(0xFFDDEBFA)
private val SYNC_ICON_FG = Color(0xFF3E7BB8)

private val PAGE_BG = Color(0xFFFDF3F6)
private val INK = Color(0xFF3D3136)
private val INK_MUTED = Color(0xFF8E7C84)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenRecord: (Int) -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    /** 进行中的喂奶计时（首页直接显示并可结束） */
    ongoingFeeding: com.example.xiaoouou.data.entity.Feeding? = null,
    onStartFeeding: () -> Unit = {},
    onPauseFeeding: () -> Unit = {},
    onResumeFeeding: () -> Unit = {},
    onSwitchSide: () -> Unit = {},
    onFinishFeeding: () -> Unit = {},
    onOpenKnowledge: () -> Unit = {},
    /** 打开局域网同步页 */
    onOpenSync: () -> Unit = {},
    /** 打开「首页自定义」页 */
    onOpenHomeCustomize: () -> Unit = {}
) {
    val context = LocalContext.current

    val currentChild by viewModel.currentChild.collectAsState()
    val children by viewModel.children.collectAsState()
    val recentActivities by viewModel.recentActivities.collectAsState()
    val feedingToday by viewModel.feedingCountToday.collectAsState()
    val feeding24h by viewModel.feedingCountLast24h.collectAsState()
    val sleepToday by viewModel.sleepCountToday.collectAsState()
    val sleep24h by viewModel.sleepCountLast24h.collectAsState()
    val diaperToday by viewModel.diaperCountToday.collectAsState()
    val diaper24h by viewModel.diaperCountLast24h.collectAsState()
    val todayMl by viewModel.todayTotalMl.collectAsState()
    val breastSeconds by viewModel.todayBreastSeconds.collectAsState()
    val pumpMl by viewModel.todayPumpMl.collectAsState()
    val sleepMinutes by viewModel.todayTotalSleepMinutes.collectAsState()
    val latestFeeding by viewModel.latestFeeding.collectAsState()
    val counts by viewModel.todayCounts.collectAsState()
    val metrics by viewModel.homeMetrics.collectAsState()
    val shortcuts by viewModel.homeShortcuts.collectAsState()
    // 长按时间轴卡片后待确认删除的条目
    var pendingDelete by remember { mutableStateOf<ActivityItem?>(null) }

    // 每一类「上次记录」：保留整条，便于右侧展示奶量/时长
    val lastItemByType = remember(recentActivities) {
        fun lastOf(predicate: (ActivityItem) -> Boolean): ActivityItem? =
            recentActivities.firstOrNull(predicate)

        mapOf(
            "breast" to lastOf {
                val s = it.source
                s is com.example.xiaoouou.data.entity.Feeding &&
                    (s.type == "left" || s.type == "right" || s.type == "breast")
            },
            "bottle" to lastOf {
                val s = it.source
                s is com.example.xiaoouou.data.entity.Feeding &&
                    (s.type == "bottle" || s.type == "mixed")
            },
            "pump" to lastOf {
                val s = it.source
                s is com.example.xiaoouou.data.entity.Feeding && s.type == "pump"
            },
            "sleep" to lastOf { it.category == "sleep" },
            "diaper" to lastOf { it.category == "diaper" }
        )
    }

    /** 1.4：右侧显示「上次记录内容 · 相对时间」 */
    fun infoOf(key: String, now: Long): String {
        val item = lastItemByType[key] ?: return "还没记录"
        val detail = when (key) {
            "breast" -> {
                val f = item.source as? com.example.xiaoouou.data.entity.Feeding
                val total = f?.totalSeconds() ?: 0
                when {
                    total >= 3600 -> "${total / 3600}小时${(total % 3600) / 60}分"
                    total >= 60 -> "${total / 60}分钟"
                    total > 0 -> "${total}秒"
                    else -> ""
                }
            }
            "bottle", "pump" -> {
                val f = item.source as? com.example.xiaoouou.data.entity.Feeding
                val ml = f?.amountMl ?: 0
                if (ml > 0) "${ml}ml" else ""
            }
            "sleep" -> {
                val s = item.source as? com.example.xiaoouou.data.entity.SleepRecord
                val mins = s?.durationMinutes ?: 0
                when {
                    mins >= 60 -> "${mins / 60}小时${mins % 60}分"
                    mins > 0 -> "${mins}分"
                    else -> ""
                }
            }
            "diaper" -> {
                val d = item.source as? com.example.xiaoouou.data.entity.DiaperRecord
                if (d == null) "" else buildString {
                    append(d.type)
                    d.stoolColor?.takeIf { it.isNotBlank() }?.let { append(" $it") }
                    d.stoolConsistency?.takeIf { it.isNotBlank() }?.let { append(it) }
                }
            }
            else -> ""
        }
        val ago = relativeTimeText(item.timestamp, now)
        return if (detail.isBlank()) ago else "$detail · $ago"
    }

    // 会自己走的「当前时间」：离开前台再回来也会立刻刷新
    val now = rememberNowTicker()

    // 1.4：右侧显示「上次记录的具体内容 · 相对时间」
    val childIndex = children.indexOfFirst { it.id == currentChild?.id }
    val canSwipe = children.size > 1

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        HeroHeader(
            nickname = currentChild?.nickname?.takeIf { it.isNotBlank() } ?: "宝宝",
            ageText = currentChild?.birthDate?.let { DateUtils.calculateAge(it) } ?: "月龄未知",
            avatarPath = currentChild?.avatarPath,
            onOpenProfile = onOpenProfile,
            onOpenReminders = onOpenReminders,
            lastFeedingText = latestFeeding?.let {
                // 统一按「结束时间」算：和下方横条一致，避免两处数字打架
                val endAt = when {
                    it.endTime > it.startTime -> it.endTime
                    it.startTime > 0L -> it.startTime
                    else -> it.timestamp
                }
                val ago = DateUtils.getTimeAgo(endAt, now).removeSuffix("前")
                if (ago == "刚刚" || ago == "刚刚 ") "刚刚喂过" else "距上次喂奶 $ago"
            } ?: "还没有喂奶记录",
            dotCount = children.size,
            dotIndex = if (childIndex >= 0) childIndex else 0,
            onSwipeLeft = if (canSwipe) {
                {
                    val next = (childIndex + 1).coerceAtMost(children.lastIndex)
                    if (next != childIndex) viewModel.selectChild(children[next].id)
                }
            } else null,
            onSwipeRight = if (canSwipe) {
                {
                    val prev = (childIndex - 1).coerceAtLeast(0)
                    if (prev != childIndex) viewModel.selectChild(children[prev].id)
                }
            } else null
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            // 底部留出悬浮「+」的高度，最后一条内容不会被盖住
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp)
        ) {
            item {
                TodayOverview(
                    todayMl = todayMl,
                    breastSec = breastSeconds,
                    pumpMl = pumpMl,
                    sleepMinutes = sleepMinutes,
                    diaperCount = diaperToday,
                    feedingCount = feedingToday,
                    hasHistory = latestFeeding != null || feeding24h > 0,
                    lastFeedingAt = latestFeeding?.let {
                        when {
                            it.endTime > it.startTime -> it.endTime
                            it.startTime > 0L -> it.startTime
                            else -> it.timestamp
                        }
                    },
                    counts = counts,
                    metrics = metrics,
                    ongoingType = ongoingFeeding?.type,
                    now = now,
                    onCustomize = onOpenHomeCustomize,
                    onOpen = { tab -> onOpenRecord(tab) }
                )
            }

            // 1.3：喂奶计时直接放在首页第一屏
            item {
                HomeTimerCard(
                    ongoing = ongoingFeeding,
                    onStart = onStartFeeding,
                    onPause = onPauseFeeding,
                    onResume = onResumeFeeding,
                    onSwitchSide = onSwitchSide,
                    onFinish = onFinishFeeding,
                    onBackfill = { onOpenRecord(0) }
                )
            }

            item {
                QuickAddRow(
                    // 1.4：右侧显示「上次奶量/时长 · 相对时间」
                    breastAgo = infoOf("breast", now),
                    bottleAgo = infoOf("bottle", now),
                    pumpAgo = infoOf("pump", now),
                    sleepAgo = infoOf("sleep", now),
                    diaperAgo = infoOf("diaper", now),
                    shortcuts = shortcuts,
                    onFeed = { onOpenRecord(1) },   // 1 = 亲喂页签
                    onBottle = { onOpenRecord(0) }, // 0 = 瓶喂页签
                    onPump = { onOpenRecord(6) },   // 6 = 挤奶
                    onSleep = { onOpenRecord(2) },  // 2 = 睡眠
                    onDiaper = { onOpenRecord(3) }, // 3 = 便便
                    onSync = onOpenSync
                )
            }

            // 首页不再展示时间轴：完整时间轴统一放在「时间轴」页，
            // 避免同一份记录在两个地方各显示一次。
            item {
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "完整记录在「时间轴」页按天查看",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun categoryLabel(category: String): String = when (category) {
    "feeding" -> "喂奶"
    "sleep" -> "睡眠"
    "diaper" -> "便便"
    else -> "记录"
}

/**
 * 相对时间：刚刚 / X分钟前 / X小时Y分钟前；超过 24 小时直接给日期。
 */
private fun relativeTimeText(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - timestamp
    if (diff < 0) return "刚刚"
    val minutes = (diff / 60000).toInt()
    if (minutes < 1) return "刚刚"
    if (minutes < 60) return "${minutes}分钟前"
    if (minutes < 24 * 60) {
        val hours = minutes / 60
        val rest = minutes % 60
        return if (rest == 0) "${hours}小时前" else "${hours}小时${rest}分钟前"
    }
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    return "${cal.get(java.util.Calendar.MONTH) + 1}月${cal.get(java.util.Calendar.DAY_OF_MONTH)}日"
}

/** 「12 小时 48 分」这种不带「前」的间隔文案，用于汇总卡提示。 */
private fun shortGapText(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - timestamp).coerceAtLeast(0)
    val minutes = (diff / 60000).toInt()
    return when {
        minutes < 60 -> "$minutes 分"
        minutes % 60 == 0 -> "${minutes / 60} 小时"
        else -> "${minutes / 60} 小时 ${minutes % 60} 分"
    }
}

@Composable
private fun HeroHeader(
    nickname: String,
    ageText: String,
    avatarPath: String?,
    onOpenProfile: () -> Unit,
    onOpenReminders: () -> Unit,
    lastFeedingText: String,
    dotCount: Int = 1,
    dotIndex: Int = 0,
    onSwipeLeft: (() -> Unit)? = null,
    onSwipeRight: (() -> Unit)? = null
) {
    // 头部渐变跟随主题色，底部过渡到页面背景色
    // 深色模式下压暗，否则白字压在浅粉上会看不清
    val isDarkHeader = com.example.xiaoouou.ui.theme.LocalIsDarkTheme.current
    val gradient = if (isDarkHeader) {
        Brush.verticalGradient(
            listOf(
                PeachPink.copy(alpha = 0.55f),
                PeachPink.copy(alpha = 0.22f),
                PageBackground
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(PeachPinkDeep, PeachPink, PageBackground)
        )
    }
    // 1.1：把「距上次喂奶」拆出来单独一行放大显示
    val isNever = lastFeedingText == "还没有喂奶记录"
    val bigText = if (isNever) {
        lastFeedingText
    } else {
        lastFeedingText.removePrefix("距上次喂奶 ").let {
            if (it == "刚刚喂过") "刚刚喂过" else it
        }
    }

    // 头部只放两行信息，高度收到刚好够用，避免下面空一大片
    val headerHeight = if (dotCount > 1) 146.dp else 132.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                .background(gradient)
                .then(
                    if (onSwipeLeft != null || onSwipeRight != null) {
                        Modifier.pointerInput(dotIndex) {
                            var dragged = 0f
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragged < -60f) onSwipeLeft?.invoke()
                                    else if (dragged > 60f) onSwipeRight?.invoke()
                                    dragged = 0f
                                },
                                onHorizontalDrag = { _, amount -> dragged += amount }
                            )
                        }
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .offset(x = 250.dp, y = (-58).dp)
                    .background(Color.White.copy(alpha = 0.14f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .offset(x = (-30).dp, y = 108.dp)
                    .background(Color.White.copy(alpha = 0.10f), CircleShape)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 点左上角头像 → 宝宝档案（名称/性别/生日/头像/删除）
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onOpenProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!avatarPath.isNullOrBlank()) {
                            coil.compose.AsyncImage(
                                model = java.io.File(avatarPath!!),
                                contentDescription = "宝宝头像",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = "宝宝头像",
                                tint = PeachPinkDeep,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                // 昵称 · 月龄 同行，月龄用半透明小字，不再套徽章框
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nickname,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Text(
                        text = ageText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
                // 点右上角小图标 → 最近的提醒
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable { onOpenReminders() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "最近的提醒",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 第二行：距上次喂奶，单独一行、放大加粗
            Row(verticalAlignment = Alignment.Bottom) {
                if (!isNever) {
                    Text(
                        text = "距上次喂奶",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = bigText,
                    fontSize = if (isNever) 18.sp else 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            if (dotCount > 1) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(dotCount) { i ->
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(if (i == dotIndex) 7.dp else 5.dp)
                                .background(
                                    Color.White.copy(alpha = if (i == dotIndex) 0.95f else 0.45f),
                                    CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayOverview(
    todayMl: Int,
    breastSec: Int,
    pumpMl: Int,
    sleepMinutes: Int,
    diaperCount: Int,
    feedingCount: Int,
    /** 用户勾选的指标：bottle / breast / pump / sleep / diaper */
    metrics: Set<String> = com.example.xiaoouou.data.SettingsRepository.DEFAULT_HOME_METRICS,
    /** 是否有过任何喂奶历史（决定全 0 时提示哪种文案） */
    hasHistory: Boolean = true,
    /** 最近一次喂奶的结束时刻，用于「距上次喂奶已 X」 */
    lastFeedingAt: Long? = null,
    /** 今日各类记录条数：数值为 0 但记过内容时显示「—」而不是「0」 */
    counts: HomeViewModel.TodayCounts = HomeViewModel.TodayCounts(),
    /** 正在计时的类型（bottle / left / right / pump），用于在对应格子显示「计时中」 */
    ongoingType: String? = null,
    /** 当前时间戳，由外部 tick 驱动，保证相对时间会自动变化 */
    now: Long = System.currentTimeMillis(),
    /** 点某一格跳到对应分类的记录页（0瓶喂 1亲喂 6挤奶 2睡眠 3便便）。 */
    onOpen: (Int) -> Unit = {},
    /** 点右上角小齿轮：自定义首页显示哪些内容 */
    onCustomize: () -> Unit = {}
) {
    // 按固定顺序摆格子，只渲染用户勾选的那几项
    data class Cell(
        val key: String,
        val value: String,
        val unit: String,
        val label: String,
        val accent: Color,
        val dash: Boolean,
        val timer: Boolean,
        val tab: Int
    )

    val allCells = listOf(
        Cell(
            "bottle", "$todayMl", "ml", "瓶喂/配方", PeachPinkDeep,
            todayMl == 0 && counts.bottle > 0, ongoingType == "bottle", 0
        ),
        Cell(
            "breast", "${breastSec / 60}", "分${breastSec % 60}秒", "亲喂时长", FEED_ICON_FG,
            breastSec == 0 && counts.breast > 0,
            ongoingType == "left" || ongoingType == "right", 1
        ),
        Cell(
            "pump", "$pumpMl", "ml", "今日挤奶", PUMP_ICON_FG,
            pumpMl == 0 && counts.pump > 0, ongoingType == "pump", 6
        ),
        Cell(
            "sleep", "${sleepMinutes / 60}", "时${sleepMinutes % 60}分", "今日睡眠", SLEEP_ICON_FG,
            sleepMinutes == 0 && counts.sleep > 0, false, 2
        ),
        Cell(
            "diaper", "$diaperCount", "次", "今日尿布", DIAPER_ICON_FG,
            false, false, 3
        )
    )
    val shown = allCells.filter { metrics.contains(it.key) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            // 右上角齿轮：自定义这一块显示什么
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCustomize),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.FilterList,
                        contentDescription = "自定义首页",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (shown.isEmpty()) {
                Text(
                    "首页指标都被隐藏了，点右上角设置图标可重新选择",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            } else {
                shown.chunked(3).forEachIndexed { rowIdx, rowCells ->
                    if (rowIdx > 0) Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowCells.forEachIndexed { i, cell ->
                            if (i > 0) Divider()
                            StatCell(
                                value = cell.value,
                                unit = cell.unit,
                                label = cell.label,
                                accent = cell.accent,
                                modifier = Modifier.weight(1f),
                                dash = cell.dash,
                                timerHint = cell.timer,
                                onClick = { onOpen(cell.tab) }
                            )
                        }
                        // 不足三个时补空位，保证格子宽度一致
                        repeat(3 - rowCells.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            // 纯分隔线：降低高度，弱化视觉权重
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .height(1.dp)
                    .background(Color(0xFFF3E4E9))
            )
            Spacer(Modifier.height(8.dp))
            Text(
                // 不再给「建议 X 次」这种评价性数字：半夜喂奶看到只会增加焦虑。
                text = when {
                    feedingCount > 0 -> {
                        when {
                            todayMl > 0 -> "今天已喂 $feedingCount 次 · 共 ${todayMl}ml"
                            breastSec > 0 -> "今天已喂 $feedingCount 次"
                            else -> "今天已喂 $feedingCount 次 · 未填奶量"
                        }
                    }
                    !hasHistory -> "先记一笔，之后就能看趋势了"
                    lastFeedingAt != null &&
                        now - lastFeedingAt > 4 * 60 * 60 * 1000L ->
                        "距上次喂奶已 ${shortGapText(lastFeedingAt!!, now)}，要记一笔吗？"
                    else -> "今天还没记录，点下面的按钮开始"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp)
            )
        }
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(Color(0xFFF2E3E8))
    )
}

/**
 * 1.3：首页直接可用的喂奶计时卡。
 *
 * 计时状态完全来自数据库里的 startTime（后台/杀进程后重进也能接着算），
 * 不依赖内存里的计时器。
 */
@Composable
private fun HomeTimerCard(
    ongoing: com.example.xiaoouou.data.entity.Feeding?,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSwitchSide: () -> Unit,
    onFinish: () -> Unit,
    onBackfill: () -> Unit
) {
    // 每秒刷新一次，暂停时停表
    var now by remember(ongoing?.id) {
        mutableStateOf(System.currentTimeMillis())
    }
    if (ongoing != null) {
        androidx.compose.runtime.LaunchedEffect(ongoing.id, ongoing.pausedAt) {
            while (true) {
                now = System.currentTimeMillis()
                kotlinx.coroutines.delay(if (ongoing.pausedAt > 0L) 1000L else 1000L)
            }
        }
    }

    val running = ongoing != null
    val paused = ongoing?.pausedAt ?: 0L > 0L
    val isBreast = ongoing != null && ongoing.type != "bottle"
    val bg = if (running && !paused) Color(0xFFE8F1FC) else CardSurface

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .shadow(6.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            if (!running) {
                Text(
                    "喂奶计时",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PeachPinkDeep)
                            .clickable(onClick = onStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "开始喂奶",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PeachPinkLight)
                            .clickable(onClick = onBackfill)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "补记",
                            color = PeachPinkDeep,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                val sec = ongoing!!.liveElapsedSec(now)
                val timeText = if (sec >= 3600) {
                    "${sec / 3600}小时${(sec % 3600) / 60}分"
                } else {
                    String.format(java.util.Locale.CHINA, "%02d:%02d", sec / 60, sec % 60)
                }
                val sideText = when (ongoing.type) {
                    "left" -> " · 左侧"
                    "right" -> " · 右侧"
                    else -> ""
                }
                Text(
                    text = if (paused) "已暂停$sideText" else "正在喂奶中$sideText",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant
                    else BOTTLE_ICON_FG
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    timeText,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else BOTTLE_ICON_FG
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardAction(
                        text = if (paused) "继续" else "暂停",
                        onClick = if (paused) onResume else onPause,
                        filled = false,
                        modifier = Modifier.weight(1f)
                    )
                    if (isBreast) {
                        Spacer(Modifier.width(8.dp))
                        CardAction(
                            text = if (ongoing.type == "left") "切到右侧" else "切到左侧",
                            onClick = onSwitchSide,
                            filled = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    CardAction(
                        text = "结束",
                        onClick = onFinish,
                        filled = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CardAction(
    text: String,
    onClick: () -> Unit,
    filled: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (filled) PeachPinkDeep else PeachPinkLight)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (filled) Color.White else PeachPinkDeep,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun StatCell(
    value: String,
    unit: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    /** 记过内容但数值为 0：显示「—」，单位一起隐藏 */
    dash: Boolean = false,
    /** 该类型正在计时：显示「计时中」并带一个呼吸点 */
    timerHint: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClick)
                } else Modifier
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (timerHint) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(accent.copy(alpha = 0.85f), CircleShape)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "计时中",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        } else if (dash) {
            Text(
                text = "—",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = accent.copy(alpha = 0.55f)
            )
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = unit,
                    fontSize = 10.sp,
                    color = accent.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 快捷入口：横条样式。
 *
 * 每一行都是「图标 + 名称 + 今日数据 + 箭头」，整条都可点，
 * 点进去是对应分类的记录页（可补记、可修改），不会凭空生成记录。
 */
@Composable
private fun QuickAddRow(
    breastAgo: String,
    bottleAgo: String,
    pumpAgo: String,
    sleepAgo: String,
    diaperAgo: String,
    /** 用户勾选的快捷入口：nurse / bottle / pump / sleep / diaper / sync */
    shortcuts: Set<String> = com.example.xiaoouou.data.SettingsRepository.DEFAULT_HOME_SHORTCUTS,
    onFeed: () -> Unit,
    onBottle: () -> Unit,
    onPump: () -> Unit,
    onSleep: () -> Unit,
    onDiaper: () -> Unit,
    onSync: () -> Unit = {}
) {
    data class Item(
        val key: String,
        val label: String,
        val ago: String,
        val icon: ImageVector,
        val bg: Color,
        val fg: Color,
        val onClick: () -> Unit
    )

    val all = listOf(
        Item("nurse", "亲喂", breastAgo, Icons.Default.Favorite, FEED_ICON_BG, FEED_ICON_FG, onFeed),
        Item("bottle", "瓶喂", bottleAgo, Icons.Default.LocalDrink, BOTTLE_ICON_BG, BOTTLE_ICON_FG, onBottle),
        Item("pump", "挤奶", pumpAgo, Icons.Default.WaterDrop, PUMP_ICON_BG, PUMP_ICON_FG, onPump),
        Item("sleep", "睡眠", sleepAgo, Icons.Default.Bedtime, SLEEP_ICON_BG, SLEEP_ICON_FG, onSleep),
        Item(
            "diaper", "便便", diaperAgo,
            Icons.Default.BabyChangingStation, DIAPER_ICON_BG, DIAPER_ICON_FG, onDiaper
        ),
        Item(
            "sync", "同步", "和另一台手机合并",
            Icons.Default.Sync, SYNC_ICON_BG, SYNC_ICON_FG, onSync
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        all.filter { shortcuts.contains(it.key) }.forEach { item ->
            QuickBar(item.label, item.ago, item.icon, item.bg, item.fg, item.onClick)
        }
    }
}

@Composable
private fun QuickBar(
    label: String,
    agoText: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = agoText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun QuickCircle(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .shadow(5.dp, CircleShape)
                .background(bg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TimelineRow(
    activity: ActivityItem,
    todayCount: Int,
    last24hCount: Int,
    onLongPress: () -> Unit,
    onClick: () -> Unit = {},
    now: Long = System.currentTimeMillis()
) {
    val bg: Color
    val fg: Color
    val icon: ImageVector
    val title: String
    when (activity.category) {
        "feeding" -> {
            bg = FEED_ICON_BG; fg = FEED_ICON_FG; icon = Icons.Default.LocalDrink; title = "喂奶"
        }
        "sleep" -> {
            bg = SLEEP_ICON_BG; fg = SLEEP_ICON_FG; icon = Icons.Default.Bedtime; title = "睡眠"
        }
        else -> {
            bg = DIAPER_ICON_BG; fg = DIAPER_ICON_FG; icon = Icons.Default.BabyChangingStation; title = "换尿布"
        }
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        // 左侧时间轴：竖线 + 图标节点
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(52.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(bg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, title, tint = fg, modifier = Modifier.size(20.dp))
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(42.dp)
                    .background(Color(0xFFF1DCE4))
            )
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, bottom = 12.dp)
                .shadow(3.dp, RoundedCornerShape(16.dp))
                // 长按卡片弹出删除确认；卡片上不再放「+」，
                // 避免误触后在用户不知情的情况下多出一条记录。
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongPress
                ),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${activity.detail} · ${DateUtils.getTimeAgo(activity.timestamp, now)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "今日 $todayCount 次 · 近24h $last24hCount 次 · 长按可删除",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(PeachPinkLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "🍼", style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "今天还没有记录哦",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "点上方圆形图标，或底部大号「+」\n一键记下宝宝的吃喝拉撒睡",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
