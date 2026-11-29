package com.example.xiaoouou.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_SYSTEM
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_TIME
import com.example.xiaoouou.data.DARK_MODE_FORCE_OFF
import com.example.xiaoouou.data.DARK_MODE_FORCE_ON
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight
import com.example.xiaoouou.util.DateUtils

private const val PRIVACY_TEXT = "本应用仅在本机保存宝宝喂养与体重数据，不上传服务器，不收集个人身份信息。数据随应用卸载而删除。"
private const val DISCLAIMER_TEXT = "本应用提供的喂养建议与提醒仅供参考，不构成医疗建议。如宝宝出现不适，请及时咨询专业医生。"

/** 更新日志：本地维护，新增版本时在最前面加一条即可。 */
private val CHANGELOG: List<Triple<String, String, List<String>>> = listOf(
    Triple(
        "v2.4.2",
        "2026-11-29",
        listOf(
            "修复：同步后像「95ml 48分59秒 / 49分0秒」这种同一次喂奶的两条没被认出来——查重改成按开始时刻和时间区间重叠判断",
            "同步完成后会自动检查一次疑似重复，并弹窗让你一键合并（保留较早的一条），不再需要自己去设置里找",
            "时间轴的「9小时前」改成「9小时13分钟前」，分钟也说清楚",
            "「自动同步提醒」默认改为关闭，需要的话在 设置 → 数据与同步 里自己打开"
        )
    ),
    Triple(
        "v2.4.1",
        "2026-11-28",
        listOf(
            "修复：疑似重复检测可能把「同一条记录」和它自己配成一对",
            "同步内容说明改成字段级合并（不再是「只补充对方没有的」）"
        )
    ),
    Triple(
        "v2.4.0",
        "2026-11-28",
        listOf(
            "同步内核重写：改成「操作日志 + 字段级合并」，两台手机对等，没有主机",
            "同一字段两边都改过时按版本号裁决（大的赢，平手比设备号），不会整条覆盖",
            "删除改为软删除并会同步过去：删掉的记录不会再「复活」",
            "同步后 60 秒内的相同记录会标成「疑似重复」，在设置里确认后合并，不会自动删",
            "数据库升级到 v14，老数据自动转成同步日志；旧版手机将无法与本版互相同步，两台请都升级"
        )
    ),
    Triple(
        "v2.3.9",
        "2026-11-27",
        listOf(
            "修复：同步/恢复之后日记里出现一排「媒体不可用」的灰块——不再把另一台手机的图片路径抄过来，启动时会顺手清掉已经写坏的",
            "同步包（蓝牙/微信）现在也会合并日记文字；照片、视频仍然请用「局域网快速同步」",
            "同步包相关文案写清楚了：只同步文字"
        )
    ),
    Triple(
        "v2.3.8",
        "2026-11-26",
        listOf(
            "修复：同步 / 恢复数据后冒出一个跑了几十小时的「正在喂奶中」，还以为要一条条点「结束」——没填开始时间的瞬时记录不会再被还原成进行中",
            "修复：挤奶在时间轴上出现「23:24 → 12:44」这种跨度，挤奶本来就没有时长",
            "修复：同步旧数据后「该喂奶了」会补弹很久以前的提醒，过期超过 3 小时不再补",
            "启动时自动修一次已经被写坏的记录（跑飞的计时、挤奶的假跨度）"
        )
    ),
    Triple(
        "v2.3.7",
        "2026-11-26",
        listOf(
            "新增「自动同步提醒」：和同步过的手机处在同一个 WiFi、用满 1 分钟后，会问你要不要同步；点「开始同步」直接合并，点「不用了」就不打扰",
            "同步成功过的手机才会被记住，不会对陌生设备弹窗；同一台手机 6 小时内最多问一次",
            "设置 → 数据与同步 里可以随时关掉「自动同步提醒」"
        )
    ),
    Triple(
        "v2.3.6",
        "2026-11-25",
        listOf(
            "修复：视频画面被裁掉 / 贴在左上角、旁边留一大片黑 —— 改为先读视频真实宽高比，再等比铺满并居中",
            "竖着拍的视频现在按竖屏铺满高度（带左右黑边），不会横向裁切"
        )
    ),
    Triple(
        "v2.3.5",
        "2026-11-25",
        listOf(
            "修复：视频播放时画面贴在左上角、底下空一大片黑，现在跟着可用区域等比居中",
            "看图时左右滑到底会继续切到上一条 / 下一条日记的图（顶部显示是哪天哪张）",
            "视频播完停在结尾，按钮变回播放；再点从头上开始"
        )
    ),
    Triple(
        "v2.3.4",
        "2026-11-25",
        listOf(
            "日记里的图片点一下就进全屏：双指缩放、双击放大、多张左右翻页",
            "日记里的视频点一下就播放：自动开播，带播放/暂停、进度条和时长",
            "修复：视频播完再点播放会从头开始，退出查看器时自动停止播放"
        )
    ),
    Triple(
        "v2.3.3",
        "2026-11-25",
        listOf(
            "局域网同步可以勾选要传的内容（喂奶 / 睡眠 / 便便 / 成长 / 日记 / 提醒 / 健康 / 图片视频），选择会记住",
            "局域网同步加了进度条：准备数据 → 发送 → 接收 → 合并，并显示已传 / 总量的 MB",
            "修复：同步报「同步失败，请检查 WiFi 连接」——对方中途退出过同步页端口会变，现在会直说原因并提示刷新重试",
            "同步改成先后有序传输：两台手机数据多时不会再互相把连接写满卡住；对方是旧版本时自动只同步文字",
            "时间轴里的记录点一下就能改（喂奶 / 睡眠 / 便便 / 成长），不用再回记录页找"
        )
    ),
    Triple(
        "v2.3.2",
        "2026-11-25",
        listOf(
            "修复：切换深色模式时界面会卡住一两秒（点击后立刻打勾，配色对象改为缓存）",
            "「跟随时间」到点会自动切深色/浅色，不用重启 App",
            "局域网同步现在连日记图片、视频和便便照片一起传",
            "记录页的喂奶时长改为补记 / 计时 / 修改三种来源都能显示，修改后不会再丢",
            "时间选择器改成华为/EMUI 风格的滚轮（时 / 分 / 日 / 月 / 年），支持 24 小时制",
            "喂奶提醒改成只填「提醒间隔」，去掉看起来像设闹钟的表盘",
            "编辑记录不再改动 syncId，避免两台手机同步出重复记录"
        )
    ),
    Triple(
        "v2.3.1",
        "2026-11-23",
        listOf("修复：侧滑返回在二级页面会直接弹「退出」，现在改为先返回上一层")
    ),
    Triple(
        "v2.3.0",
        "2026-11-23",
        listOf(
            "首页可自定义：汇总卡显示哪几项、快捷入口放哪几个（含「局域网同步」入口）",
            "设置页拆成二级页面：提醒与推送 / 外观与主题 / 数据与同步 / 关于"
        )
    ),
    Triple(
        "v2.2.5",
        "2026-11-23",
        listOf(
            "时间轴每日小结改成：总计喂奶 N次 X ml，其中母乳 … · 配方奶 … · 挤奶 …"
        )
    ),
    Triple(
        "v2.2.4",
        "2026-11-23",
        listOf(
            "每日小结写清楚每一类：母乳 N次 X ml · 亲喂 N次 · 配方奶 N次 X ml · 挤奶 N次 X ml"
        )
    ),
    Triple(
        "v2.2.3",
        "2026-11-23",
        listOf(
            "首页与时间轴的统计口径统一：跨天记录（如 23:48 喂到 00:13）两边归属同一天"
        )
    ),
    Triple(
        "v2.2.2",
        "2026-11-23",
        listOf(
            "修复深色模式下文字看不清：自定背景色时文字深浅跟随背景",
            "深色模式下首页顶部渐变压暗，白字不再压在浅粉上",
            "补记弹窗里的选项块颜色跟随主题"
        )
    ),
    Triple(
        "v2.2.1",
        "2026-11-23",
        listOf(
            "修复：从后台/桌面回到 App 后，\u300c距上次喂奶\u300d等相对时间不刷新"
        )
    ),
    Triple(
        "v2.2.0",
        "2026-11-23",
        listOf(
            "新增「局域网快速同步」：同一 WiFi 下自动发现，一键合并全部数据（喂奶、睡眠、便便、成长、日记、提醒、健康）",
            "提醒间隔滚轮的颜色与分割线跟随主题"
        )
    ),
    Triple(
        "v2.1.9",
        "2026-11-23",
        listOf(
            "喂奶提醒的间隔改为滚轮选择（上午/下午 · 时 · 分）",
            "每日小结严格按参考样式显示为一行：母乳 / 瓶喂 / 配方奶 / 挤奶"
        )
    ),
    Triple(
        "v2.1.8",
        "2026-11-21",
        listOf(
            "汇总卡数值为 0 但当天有记录时显示「—」，不再和「已喂 N 次」矛盾",
            "计时中时对应格子显示「计时中」",
            "时间轴卡片去掉重复的起始时间，奶量为空时不显示「瓶喂 0ml」",
            "日记图片保持原比例，不再被裁成方图",
            "设置页去掉重复的「宝宝昵称」，改为宝宝卡片右侧铅笔编辑资料",
            "新增本更新日志"
        )
    ),
    Triple(
        "v2.1.7",
        "2026-11-21",
        listOf("收紧首页顶部高度，内容整体上移")
    ),
    Triple(
        "v2.1.6",
        "2026-11-21",
        listOf("每日小结改用「母乳：N次 · 瓶喂 X ml · 配方奶：N次」的叫法")
    ),
    Triple(
        "v2.1.5",
        "2026-11-21",
        listOf(
            "汇总卡缩小",
            "计时结束后补全瓶喂/亲喂、母乳/奶粉、奶量",
            "时间轴每日小结分色显示"
        )
    ),
    Triple(
        "v2.1.4",
        "2026-11-21",
        listOf(
            "首页顶部重排，「距上次喂奶」单独放大",
            "首页可直接开始/暂停/结束喂奶计时",
            "底部导航精简为 4 项，提醒移入铃铛、知识移入设置",
            "多宝宝支持首页左右滑动切换",
            "设置页「数据迁移」上提，并在首次启动引导导入"
        )
    ),
    Triple(
        "v2.1.2",
        "2026-11-20",
        listOf("亲喂也支持通知栏计时，可切左右侧 / 暂停 / 结束")
    ),
    Triple(
        "v2.1.0",
        "2026-11-20",
        listOf("奶瓶喂养计时进入通知栏与锁屏，支持暂停与结束")
    ),
    Triple(
        "v2.0.9",
        "2026-11-20",
        listOf("首页汇总卡的 5 个数字都可以点进对应记录")
    )
)

private val AVATAR_COLORS = listOf(
    Color(0xFFFFD6E0),
    Color(0xFFD8E6FB),
    Color(0xFFD9EEE0),
    Color(0xFFFDEBC8),
    Color(0xFFE7DCFB)
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenKnowledge: () -> Unit = {},
    onOpenLanSync: () -> Unit = {}
) {
    val context = LocalContext.current
    val darkMode by viewModel.darkModeOverride.collectAsState()
    // 点了主题模式立刻打勾，不等 DataStore 往返：
    // 切换深色要把整棵界面重绘一遍，慢一点的机型上会顿一秒，没有即时反馈就像卡死
    var pendingDarkMode by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(darkMode) {
        if (pendingDarkMode != null && pendingDarkMode == darkMode) pendingDarkMode = null
    }
    val shownDarkMode = pendingDarkMode ?: darkMode
    val nickname = viewModel.nickname.value
    val children = viewModel.allChildren.value
    val currentChildId = viewModel.currentChildId.value

    var nicknameInput by remember { mutableStateOf(nickname) }
    var dialogTitle by remember { mutableStateOf("") }
    var dialogBody by remember { mutableStateOf("") }
    var showAddChildDialog by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    // 正在编辑资料的宝宝（点卡片右侧铅笔进入）
    var editingChild by remember { mutableStateOf<com.example.xiaoouou.data.entity.Child?>(null) }
    var showChangelog by remember { mutableStateOf(false) }
    // 0 = 设置主页；1 提醒与推送；2 外观与主题；3 数据与同步；4 关于
    var settingsPage by remember { mutableStateOf(0) }
    // 二级页共用同一个 LazyColumn：切页时回到顶部，否则从主页滑到底再进来
    // 会直接停在「字体大小 / 宝宝主题色」那一屏，看不到主题模式
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(settingsPage) {
        listState.scrollToItem(0)
    }
    // 返回键 / 侧滑返回：在二级页时先回设置主页，而不是直接问退出
    androidx.activity.compose.BackHandler(enabled = settingsPage != 0) {
        settingsPage = 0
    }
    var newChildNickname by remember { mutableStateOf("") }

    val restorePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.restoreData(context, uri)
    }

    // 多机同步：接收另一台手机的同步包并合并
    val syncPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.importSync(context, uri)
    }

    // 每宝宝独立背景图
    val bgImagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleBgImage(uri, context, viewModel)
    }

    // 导入其他 App 的喂奶 CSV
    val csvPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFeedingCsv(context, uri)
    }

    val childTheme = viewModel.childTheme.collectAsState().value
    val fontScalePercent = viewModel.fontScalePercent.collectAsState().value
    val feedReminderOn = viewModel.feedReminderEnabled.collectAsState().value
    val feedReminderMinutes = viewModel.feedReminderMinutes.collectAsState().value
    val watchPushFeedOn = viewModel.watchPushFeed.collectAsState().value
    val watchPushReminderOn = viewModel.watchPushReminder.collectAsState().value
    val watchPushDailyOn = viewModel.watchPushDaily.collectAsState().value
    val watchDailyHour = viewModel.watchDailyHour.collectAsState().value
    val autoSyncPromptOn = viewModel.autoSyncPromptEnabled.collectAsState().value
    val duplicates = viewModel.duplicates.collectAsState().value

    if (!showNicknameDialog && nicknameInput != nickname) {
        nicknameInput = nickname
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        SettingsHero()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp)
        ) {
            // 5.1：数据迁移放最前面——这是从竞品迁过来的唯一通道
            if (settingsPage != 0) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .clickable { settingsPage = 0 },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "返回设置",
                            tint = PeachPinkDeep,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when (settingsPage) {
                                1 -> "提醒与推送"
                                2 -> "外观与主题"
                                3 -> "数据与同步"
                                else -> "关于"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PeachPinkDeep
                        )
                    }
                }
            }
            if (settingsPage == 0) {
            item {
                SectionTitle("数据迁移")
            }
            item {
                SettingCard(
                    icon = Icons.Default.Add,
                    title = "导入其他 App 的喂奶数据",
                    subtitle = "从宝宝树 / 亲宝宝等 App 导出 CSV，一键迁移历史记录",
                    onClick = { csvPicker.launch(arrayOf("*/*")) }
                )
            }

            item {
                SectionTitle("育儿知识")
            }
            item {
                SettingCard(
                    icon = Icons.Default.Book,
                    title = "育儿知识库",
                    subtitle = "653 条喂养、睡眠、护理与成长知识",
                    onClick = onOpenKnowledge
                )
            }

            }
            if (settingsPage == 0) {
            item {
                SectionTitle("宝宝管理")
            }

            if (children.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface)
                    ) {
                        Text(
                            text = "还没有宝宝资料，点下方按钮添加吧~",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(children, key = { it.id }) { child ->
                    ChildRow(
                        nickname = child.nickname,
                        subtitle = "${DateUtils.formatDate(child.birthDate)} · ${DateUtils.calculateAge(child.birthDate)}",
                        avatarColor = AVATAR_COLORS[(child.id % AVATAR_COLORS.size).toInt()],
                        selected = child.id == currentChildId,
                        onClick = {
                            if (child.id == currentChildId) {
                                // 已经是当前宝宝：直接进资料编辑，避免点了没反应
                                editingChild = child
                            } else {
                                viewModel.selectChild(child.id)
                                Toast.makeText(
                                    context,
                                    "已切换到「${child.nickname}」，记录将保存到ta名下",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onEdit = { editingChild = child }
                    )
                }
            }

            item {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        newChildNickname = ""
                        showAddChildDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PeachPink,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("添加宝宝", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            }
            if (settingsPage == 2) {
            item {
                val chooseMode: (Int) -> Unit = { mode ->
                    pendingDarkMode = mode
                    viewModel.setDarkMode(mode)
                }
                SectionTitle("主题模式")
                ThemeCard(
                    label = "跟随系统",
                    icon = Icons.Default.SettingsBrightness,
                    selected = shownDarkMode == DARK_MODE_FOLLOW_SYSTEM
                ) { chooseMode(DARK_MODE_FOLLOW_SYSTEM) }
                ThemeCard(
                    label = "跟随时间（19:00 - 8:00 深色）",
                    icon = Icons.Default.DarkMode,
                    selected = shownDarkMode == DARK_MODE_FOLLOW_TIME
                ) { chooseMode(DARK_MODE_FOLLOW_TIME) }
                ThemeCard(
                    label = "强制浅色",
                    icon = Icons.Default.LightMode,
                    selected = shownDarkMode == DARK_MODE_FORCE_OFF
                ) { chooseMode(DARK_MODE_FORCE_OFF) }
                ThemeCard(
                    label = "强制深色",
                    icon = Icons.Default.DarkMode,
                    selected = shownDarkMode == DARK_MODE_FORCE_ON
                ) { chooseMode(DARK_MODE_FORCE_ON) }
            }

            item {
                SectionTitle("字体大小")
                FontScaleCard(
                    current = fontScalePercent,
                    onSelect = { viewModel.setFontScalePercent(it) }
                )
            }

            }
            if (settingsPage == 1) {
            item {
                SectionTitle("喂奶提醒")
                FeedReminderCard(
                    enabled = feedReminderOn,
                    minutes = feedReminderMinutes,
                    onToggle = { viewModel.setFeedReminder(it) },
                    onMinutes = { viewModel.setFeedReminder(feedReminderOn, it) }
                )
            }

            item {
                SectionTitle("手表推送")
                WatchPushCard(
                    feedOn = watchPushFeedOn,
                    reminderOn = watchPushReminderOn,
                    dailyOn = watchPushDailyOn,
                    dailyHour = watchDailyHour,
                    onFeed = { viewModel.setWatchPushFeed(it) },
                    onReminder = { viewModel.setWatchPushReminder(it) },
                    onDaily = { viewModel.setWatchPushDaily(context, it, watchDailyHour) },
                    onHour = { viewModel.setWatchDailyHour(context, it) }
                )
            }

            }
            if (settingsPage == 2) {
            item {
                SectionTitle("宝宝主题色")
                AppearanceSection(
                    theme = childTheme,
                    onPreset = { viewModel.setThemePreset(it) },
                    onCustomColor = { viewModel.setCustomThemeColor(it) },
                    onBgColor = { viewModel.setBackgroundColor(it) },
                    onPickImage = {
                        bgImagePicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    onClearBg = { viewModel.clearBackground() }
                )
            }

            }
            if (settingsPage == 4) {
            item {
                SectionTitle("关于")
                SettingCard(
                    icon = Icons.Default.Info,
                    title = "更新日志",
                    subtitle = "看看每个版本改了什么",
                    onClick = { showChangelog = true }
                )
                SettingCard(
                    icon = Icons.Default.Shield,
                    title = "隐私政策",
                    subtitle = "数据仅保存在本机",
                    onClick = {
                        dialogTitle = "隐私政策"
                        dialogBody = PRIVACY_TEXT
                    }
                )
                SettingCard(
                    icon = Icons.Default.Info,
                    title = "免责声明",
                    subtitle = "建议仅供参考，不构成医疗诊断",
                    onClick = {
                        dialogTitle = "免责声明"
                        dialogBody = DISCLAIMER_TEXT
                    }
                )
                SettingCard(
                    icon = Icons.Default.Download,
                    title = "导出数据表格（CSV）",
                    subtitle = "Excel / WPS 可直接打开",
                    onClick = { viewModel.exportCsv(context) }
                )
                }
            }

            if (settingsPage == 3) {
                item {
                SectionTitle("多机同步")
                SettingCard(
                    icon = Icons.Default.Wifi,
                    title = "局域网快速同步",
                    subtitle = "同一 WiFi 下自动发现，一键合并",
                    onClick = onOpenLanSync
                )
                // 自动同步提醒：开关放在这里，和同步入口挨着，找得到也关得掉
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "自动同步提醒",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "同一 WiFi 下用满 1 分钟，如果发现同步过的手机，就问你要不要同步",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = autoSyncPromptOn,
                            onCheckedChange = { viewModel.setAutoSyncPromptEnabled(it) }
                        )
                    }
                }
                SettingCard(
                    icon = Icons.Default.Check,
                    title = "检查疑似重复记录",
                    subtitle = "同步后 60 秒内的相同记录：确认后再合并，不会自动删",
                    onClick = { viewModel.checkDuplicates() }
                )
                SettingCard(
                    icon = Icons.Default.Share,
                    title = "发送同步包到另一台手机",
                    // 说清楚边界：同步包只有文字，照片/视频要用局域网同步
                    subtitle = "用蓝牙 / 微信发送；只同步文字，照片视频请用上面的局域网同步",
                    onClick = { viewModel.exportSync(context) }
                )
                SettingCard(
                    icon = Icons.Default.Restore,
                    title = "接收同步包并合并",
                    subtitle = "只补充缺失记录，不覆盖本机数据",
                    onClick = { syncPicker.launch("*/*") }
                )
                Text(
                    "两台手机的宝宝按「昵称 + 生日」配对；" +
                        "双胞胎昵称不同就能各自对上，不会串数据。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                )
                SettingCard(
                    icon = Icons.Default.Download,
                    title = "导出备份（JSON）",
                    subtitle = "用于本应用恢复，不能直接用表格打开",
                    onClick = { viewModel.exportData(context) }
                )
                SettingCard(
                    icon = Icons.Default.Restore,
                    title = "从备份恢复",
                    subtitle = "选择之前导出的 backup.json",
                    onClick = { restorePicker.launch("*/*") }
                )
                val exportMessage = viewModel.exportMessage.collectAsState().value
                if (exportMessage.isNotEmpty()) {
                    Text(
                        text = exportMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                    )
                }
            }
            }

            if (settingsPage == 0) {
                item {
                    SectionTitle("更多设置")
                    SettingCard(
                        icon = Icons.Default.Notifications,
                        title = "提醒与推送",
                        subtitle = "喂奶间隔提醒、手表通知",
                        onClick = { settingsPage = 1 }
                    )
                    SettingCard(
                        icon = Icons.Default.Palette,
                        title = "外观与主题",
                        subtitle = "主题模式、字体大小、宝宝主题色",
                        onClick = { settingsPage = 2 }
                    )
                    SettingCard(
                        icon = Icons.Default.Sync,
                        title = "数据与同步",
                        subtitle = "局域网同步、同步包、备份与恢复",
                        onClick = { settingsPage = 3 }
                    )
                    SettingCard(
                        icon = Icons.Default.Info,
                        title = "关于",
                        subtitle = "更新日志、隐私政策、免责声明",
                        onClick = { settingsPage = 4 }
                    )
                }
            }
            item {
                Spacer(Modifier.height(20.dp))
                val pkgInfo = remember {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0)
                    }.getOrNull()
                }
                val versionName = pkgInfo?.versionName ?: "未知"
                val versionCode = if (android.os.Build.VERSION.SDK_INT >= 28) {
                    pkgInfo?.longVersionCode ?: 0L
                } else {
                    @Suppress("DEPRECATION")
                    (pkgInfo?.versionCode ?: 0).toLong()
                }
                // 版本号：方便确认装的是哪一版
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "小欧欧 v$versionName（$versionCode）",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "© 2026 小欧欧 · 由 最爱小布丁 倾情打造",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val dupList = duplicates
    if (dupList != null) {
        AlertDialog(
            onDismissRequest = { viewModel.closeDuplicates() },
            title = {
                Text(
                    if (dupList.isEmpty()) "没有发现疑似重复"
                    else "发现 ${dupList.size} 组疑似重复"
                )
            },
            text = {
                if (dupList.isEmpty()) {
                    Text("同步后 60 秒内没有内容相同的记录。")
                } else {
                    Column(
                        modifier = Modifier
                            .height(360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            "两条记录时间相差不超过 60 秒、内容接近。选一条保留，另一条会被标记删除（不会真的丢，两台手机会一起消失）。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        val fmt = java.text.SimpleDateFormat("M月d日 HH:mm")
                        dupList.forEach { c ->
                            Text(
                                "${fmt.format(java.util.Date(c.timestamp))} · ${c.keepLabel}  ↔  ${c.dropLabel}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row {
                                TextButton(onClick = { viewModel.resolveDuplicate(c, true) }) {
                                    Text("保留前一条", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { viewModel.resolveDuplicate(c, false) }) {
                                    Text("保留后一条", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.closeDuplicates() }) { Text("关闭") }
            }
        )
    }

    if (showAddChildDialog) {
        AlertDialog(
            onDismissRequest = { showAddChildDialog = false },
            title = { Text("添加宝宝") },
            text = {
                OutlinedTextField(
                    value = newChildNickname,
                    onValueChange = { newChildNickname = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addChild(newChildNickname)
                        showAddChildDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PeachPink,
                        contentColor = Color.White
                    )
                ) {
                    Text("确认")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddChildDialog = false }) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // 宝宝资料编辑：昵称 + 性别 + 生日（原「宝宝昵称」分组并入这里）
    editingChild?.let { child ->
        var nameInput by remember(child.id) { mutableStateOf(child.nickname) }
        var genderInput by remember(child.id) {
            mutableStateOf(child.gender.ifBlank { "未知" })
        }
        var birthInput by remember(child.id) { mutableStateOf(child.birthDate) }
        AlertDialog(
            onDismissRequest = { editingChild = null },
            title = { Text("编辑宝宝资料") },
            text = {
                Column {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("昵称") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("性别", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row {
                        listOf("男", "女").forEach { g ->
                            val sel = genderInput.startsWith(g)
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) PeachPink else PeachPinkLight)
                                    .clickable { genderInput = g }
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    if (g == "男") "男宝宝" else "女宝宝",
                                    color = if (sel) Color.White else PeachPinkDeep,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("出生日期", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PeachPinkLight)
                            .clickable {
                                com.example.xiaoouou.util.DateTimePickerHelper.pickDateKeepingTime(
                                    context, birthInput
                                ) { picked -> birthInput = picked }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            DateUtils.formatDate(birthInput),
                            color = PeachPinkDeep,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveChildProfile(
                            id = child.id,
                            nickname = nameInput,
                            gender = genderInput,
                            birthDate = birthInput,
                            avatarPath = child.avatarPath
                        )
                        editingChild = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PeachPink,
                        contentColor = Color.White
                    )
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingChild = null }) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("更新日志") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.height(380.dp)
                ) {
                    items(CHANGELOG.size) { idx ->
                        val (version, date, points) = CHANGELOG[idx]
                        Column(Modifier.padding(bottom = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    version,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachPinkDeep,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            points.forEach { p ->
                                Text(
                                    "· $p",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) { Text("知道了") }
            }
        )
    }

    if (showNicknameDialog) {
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            title = { Text("宝宝昵称") },
            text = {
                OutlinedTextField(
                    value = nicknameInput,
                    onValueChange = { nicknameInput = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveNickname(nicknameInput)
                        showNicknameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PeachPink,
                        contentColor = Color.White
                    )
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (dialogBody.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { dialogBody = "" },
            title = { Text(dialogTitle) },
            text = { Text(dialogBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = { dialogBody = "" },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PeachPink,
                        contentColor = Color.White
                    )
                ) {
                    Text("知道了")
                }
            }
        )
    }
}

@Composable
private fun SettingsHero() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PeachPinkLight, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = PeachPinkDeep
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "管理宝宝资料、主题与数据",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 字号选择：只放大文字，不改布局。 */@Composable
private fun FontScaleCard(current: Int, onSelect: (Int) -> Unit) {
    val options = listOf(
        90 to "小",
        100 to "标准（跟随系统）",
        115 to "大",
        130 to "特大"
    )
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(
                "调大后全应用的文字都会跟着变大，按钮和卡片尺寸不变。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            // 特大字号下四个选项会挤不下，用 FlowRow 自动换行而不是压扁单个选项
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (percent, label) ->
                    FilterChip(
                        selected = current == percent,
                        onClick = { onSelect(percent) },
                        label = {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                fontWeight = if (current == percent) FontWeight.Bold
                                else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "示例：宝宝今天喝了 120ml，睡了 2 小时",
                style = MaterialTheme.typography.bodyMedium,
                color = PeachPinkDeep
            )
        }
    }
}

/** 把分钟数说成人话：30 分钟 / 2 小时 / 2 小时 30 分。 */
private fun intervalText(minutes: Int): String = when {
    minutes < 60 -> "$minutes 分钟"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分"
}

/** 喂奶提醒：距离上次喂奶 N 分钟后通知。 */
@Composable
private fun FeedReminderCard(
    enabled: Boolean,
    minutes: Int,
    onToggle: (Boolean) -> Unit,
    onMinutes: (Int) -> Unit
) {
    val context = LocalContext.current
    val presets = listOf(120 to "2 小时", 180 to "3 小时", 240 to "4 小时", 300 to "5 小时")

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "喂奶提醒",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "距上次喂奶满 ${intervalText(minutes)} 提醒一次",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggle(it) }
                )
            }

            if (enabled) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "提醒间隔（隔多久提醒一次，不是闹钟时刻）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (mins, label) ->
                        FilterChip(
                            selected = minutes == mins,
                            onClick = { onMinutes(mins) },
                            label = {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor =
                                    MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                // 滚轮放进弹窗而不是直接铺在卡片里：
                // 设置页自己是一个竖向 LazyColumn，内嵌的竖向滚轮抢不到手势，滑不动
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .clickable {
                            com.example.xiaoouou.ui.picker.WheelPicker.showInterval(
                                context, minutes, onMinutes
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "自定义间隔",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        intervalText(minutes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = PeachPinkDeep
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = "修改间隔",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "每次记录喂奶后会自动顺延，不会重复打扰。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "22:00 - 7:00 只做静音提示，不会响铃吵醒宝宝。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 手表推送：选择哪些信息推到手表（走系统通知，手表自动同步）。 */
@Composable
private fun WatchPushCard(
    feedOn: Boolean,
    reminderOn: Boolean,
    dailyOn: Boolean,
    dailyHour: Int,
    onFeed: (Boolean) -> Unit,
    onReminder: (Boolean) -> Unit,
    onDaily: (Boolean) -> Unit,
    onHour: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(
                "开启后，这些内容会通过系统通知同步到配对的手表（Wear OS / 小米 / 华为等），" +
                    "抬手就能看，不必解锁手机。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            WatchPushRow("喂奶时间提醒", "距上次喂奶超时", feedOn, onFeed)
            WatchPushRow("疫苗 / 体检等日程提醒", "到点或提前提醒", reminderOn, onReminder)
            WatchPushRow("每日概况", "每天汇总一次奶量、睡眠、尿布", dailyOn, onDaily)

            if (dailyOn) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "推送时间",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(8, 12, 18, 20, 21).forEach { h ->
                        FilterChip(
                            selected = dailyHour == h,
                            onClick = { onHour(h) },
                            label = {
                                Text(
                                    "${h}:00",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor =
                                    MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "提醒通知带「稍后 30 分钟」按钮，手表上点一下就能延后，不用掏手机。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WatchPushRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionTitle(text: String) {    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun ChildRow(
    nickname: String,
    subtitle: String,
    avatarColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(avatarColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Face,
                    contentDescription = "宝宝头像",
                    tint = PeachPinkDeep,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nickname,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(PeachPink, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "当前宝宝",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            // 右侧编辑入口：改昵称/生日/性别走这里，不再单独占一个分组
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(PeachPinkLight)
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "编辑资料",
                    tint = PeachPinkDeep,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(PeachPinkLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = PeachPinkDeep,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ThemeCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        if (selected) PeachPink else PeachPinkLight,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) Color.White else PeachPinkDeep,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(PeachPink, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "已选择",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
