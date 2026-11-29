package com.example.xiaoouou

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import java.util.Calendar
import kotlinx.coroutines.launch
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_SYSTEM
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_TIME
import com.example.xiaoouou.data.DARK_MODE_FORCE_OFF
import com.example.xiaoouou.data.DARK_MODE_FORCE_ON
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.domain.KnowledgeRepository
import com.example.xiaoouou.ui.AudioViewModel
import com.example.xiaoouou.ui.DiaryScreen
import com.example.xiaoouou.ui.DiaryViewModel
import com.example.xiaoouou.ui.HistoryScreen
import com.example.xiaoouou.ui.HistoryViewModel
import com.example.xiaoouou.ui.HomeScreen
import com.example.xiaoouou.ui.HomeViewModel
import com.example.xiaoouou.ui.KnowledgeScreen
import com.example.xiaoouou.ui.OnboardingScreen
import com.example.xiaoouou.ui.RecordScreen
import com.example.xiaoouou.ui.RecordViewModel
import com.example.xiaoouou.ui.ReminderScreen
import com.example.xiaoouou.ui.ReminderViewModel
import com.example.xiaoouou.ui.SettingsScreen
import com.example.xiaoouou.ui.SettingsViewModel
import com.example.xiaoouou.ui.HomeCustomizeScreen
import com.example.xiaoouou.ui.SyncScreen
import com.example.xiaoouou.ui.SyncViewModel
import com.example.xiaoouou.ui.XiaoOuBottomBar
import androidx.compose.ui.graphics.Color
import com.example.xiaoouou.ui.theme.ThemePreset
import com.example.xiaoouou.ui.theme.isLightBackground
import com.example.xiaoouou.ui.theme.resolveDarkTheme
import com.example.xiaoouou.ui.theme.小欧欧Theme
import com.example.xiaoouou.worker.createChannel

class MainActivity : ComponentActivity() {
    private var notificationPermissionRequested = false

    /** 同步的 ViewModel 提到 Activity 层：前台/后台要能挂起和释放自动同步监听。 */
    private lateinit var syncViewModel: SyncViewModel

    private val permissionLauncher = activityResultRegistry.register(
        "post_notifications",
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // 只请求一次，结果不阻塞后续流程
    }

    private fun requestNotificationPermissionOnce() {
        if (notificationPermissionRequested) return
        notificationPermissionRequested = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED
        ) return
        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /**
     * 通知点击后要跳转的目标页。
     *
     * 用 StateFlow 而不是 remember 变量：App 已经在后台时点击通知会走
     * onNewIntent，此时 Compose 里的 remember 不会被重新初始化。
     */
    private val pendingRoute = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** 从通知「结束」按钮进来时，要问奶量的那条记录。 */
    private val pendingAskAmount = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)

    /** 结束的那条记录原本是什么类型（决定弹窗默认选中瓶喂还是亲喂）。 */
    private val pendingAskType = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    private fun handleNotificationRoute(intent: Intent?) {        if (intent == null) return
        // 通知上的「结束」：把要问奶量的记录 id 带过来
        val askId = intent.getLongExtra(
            com.example.xiaoouou.worker.EXTRA_ASK_AMOUNT, -1L
        )
        if (askId > 0L) {
            pendingAskType.value = intent.getStringExtra(
                com.example.xiaoouou.worker.EXTRA_ASK_TYPE
            )
            pendingAskAmount.value = askId
            intent.removeExtra(com.example.xiaoouou.worker.EXTRA_ASK_AMOUNT)
            intent.removeExtra(com.example.xiaoouou.worker.EXTRA_ASK_TYPE)
        }
        val route = intent.getStringExtra(
            com.example.xiaoouou.worker.EXTRA_ROUTE
        ) ?: return
        pendingRoute.value = route
        // 消费掉，避免旋转屏幕后重复跳转
        intent.removeExtra(com.example.xiaoouou.worker.EXTRA_ROUTE)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationRoute(intent)
    }

    /**
     * 处理以 VIEW 方式打开备份文件的请求：
     * 用户从文件管理器点开 backup.json 时，直接进入恢复流程。
     */
    private fun handleRestoreIntent(intent: Intent?, vm: SettingsViewModel) {
        if (intent == null) return
        if (intent.action != Intent.ACTION_VIEW) return
        val data: android.net.Uri = intent.data ?: return
        Log.i("MainActivity", "restore from external intent: $data")
        vm.restoreData(this, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 知识库为纯内存静态数据，初始化失败不应导致启动崩溃。
        try {
            KnowledgeRepository().init()
        } catch (t: Throwable) {
            Log.e("MainActivity", "KnowledgeRepository init failed", t)
        }

        try {
            createChannel(this)
        } catch (t: Throwable) {
            Log.e("MainActivity", "createChannel failed", t)
        }
        requestNotificationPermissionOnce()

        handleNotificationRoute(intent)

        val database: BabyDatabase
        try {
            database = BabyDatabase.getInstance(this)
        } catch (t: Throwable) {
            Log.e("MainActivity", "BabyDatabase init failed", t)
            setContent {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("数据库初始化失败，请重启应用")
                }
            }
            return
        }

        val settingsRepository = SettingsRepository(this)
        // 启动先自愈一遍脏数据：同步/恢复可能把瞬时记录还原成「进行中」，
        // 不修的话首页会一直挂着「正在喂奶中 XX 小时」
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.xiaoouou.data.DataRepair.run(database)
            // 把现有记录补种成 op（老数据也能参与字段级同步）
            runCatching {
                val clock = com.example.xiaoouou.sync.OpClocks.of(database)
                com.example.xiaoouou.sync.OpReconciler(database, clock).reconcile()
            }
        }
        val recordViewModel = RecordViewModel(
            database.feedingDao(),
            database.weightDao(),
            database.sleepDao(),
            database.diaperRecordDao(),
            database.healthDao(),
            settingsRepository,
            database.childDao()
        )
        val homeViewModel = HomeViewModel(
            database.feedingDao(),
            database.diaperRecordDao(),
            database.weightDao(),
            database.sleepDao(),
            database.childDao(),
            settingsRepository
        )
        val historyViewModel = HistoryViewModel(
            database.feedingDao(),
            database.weightDao(),
            database.sleepDao(),
            database.diaperRecordDao(),
            database.childDao(),
            settingsRepository
        )
        val diaryViewModel = DiaryViewModel(database.diaryEntryDao(), settingsRepository)
        val audioViewModel = AudioViewModel(database.audioNoteDao(), settingsRepository)
        val themeStore = com.example.xiaoouou.data.ChildThemeStore(this)
        // 品牌启动页只在「首次安装后的第一次打开」展示一次。
        // 用 SharedPreferences 同步读取，避免为了判断标志而多等一次异步流，
        // 保证后续每次打开都能立刻进首页（夜里喂奶不会再有亮屏一下）。
        val splashPrefs = getSharedPreferences("xiaoouou_flags", MODE_PRIVATE)
        val isFirstRunShowSplash = !splashPrefs.getBoolean("brand_splash_shown", false)
        if (isFirstRunShowSplash) {
            splashPrefs.edit().putBoolean("brand_splash_shown", true).apply()
        }

        // 首帧窗口底色：必须和当前深色模式一致，否则夜里冷启动会闪一下亮色。
        // values-night 已经处理了「跟随系统」，这里再按 App 内的设置覆盖一次，
        // 以覆盖「强制深色 / 强制浅色 / 跟随时间」这几种系统态不一致的情况。
        val cachedDarkMode = splashPrefs.getInt(
            SettingsRepository.KEY_CACHED_DARK_MODE,
            DARK_MODE_FOLLOW_SYSTEM
        )
        val startInDark = when (cachedDarkMode) {
            DARK_MODE_FORCE_ON -> true
            DARK_MODE_FORCE_OFF -> false
            DARK_MODE_FOLLOW_TIME -> SettingsRepository.isNightTime(
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            )
            else -> (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                if (startInDark) 0xFF221B1F.toInt() else 0xFFFDF3F6.toInt()
            )
        )
        val settingsViewModel = SettingsViewModel(
            settingsRepository,
            database.childDao(),
            database,
            themeStore
        )
        this.syncViewModel = SyncViewModel(applicationContext, database, settingsRepository)


        // 从外部（文件管理器/网盘）直接打开 .json 时，走恢复流程
        handleRestoreIntent(intent, settingsViewModel)

        setContent {
            // 外观：先定深浅模式，再由「当前宝宝的主题色」推导全局配色
            val childTheme = settingsViewModel.childTheme.collectAsState().value
            val darkModeOverride = settingsViewModel.darkModeOverride.collectAsState().value
            // 把主题模式同步镜像到 SharedPreferences，供下次冷启动决定窗口底色。
            // 写盘放 IO 线程：切深色时主线程本来就要重绘整棵树，别再加一次同步落盘。
            androidx.compose.runtime.LaunchedEffect(darkModeOverride) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    splashPrefs.edit()
                        .putInt(SettingsRepository.KEY_CACHED_DARK_MODE, darkModeOverride)
                        .apply()
                }
            }
            // 「跟随时间」要自己走到点：之前只在别的状态变化时顺带算一次，
            // 到了 19:00 / 8:00 不切，看起来就像设置没生效。
            var followTimeDark by remember {
                mutableStateOf(
                    SettingsRepository.isNightTime(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
                )
            }
            androidx.compose.runtime.LaunchedEffect(darkModeOverride) {
                if (darkModeOverride != DARK_MODE_FOLLOW_TIME) return@LaunchedEffect
                while (true) {
                    followTimeDark = SettingsRepository.isNightTime(
                        Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    )
                    kotlinx.coroutines.delay(60_000L)
                }
            }
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (darkModeOverride) {
                DARK_MODE_FOLLOW_SYSTEM -> systemDark
                DARK_MODE_FOLLOW_TIME -> followTimeDark
                DARK_MODE_FORCE_OFF -> false
                DARK_MODE_FORCE_ON -> true
                else -> systemDark
            }
            // 自定义色优先，其次是用预设色
            val accentSeed = remember(childTheme) {
                if (childTheme.customColor != 0) {
                    Color(childTheme.customColor)
                } else {
                    ThemePreset.of(childTheme.themePresetId).seed
                }
            }
            // 用户自定义了纯色背景时，文字深浅以背景为准：
            // 否则「深色模式 + 浅色背景」会变成白底白字，直接看不见。
            val effectiveDark = if (childTheme.bgImagePath.isBlank() && childTheme.bgColor != 0) {
                !Color(childTheme.bgColor).isLightBackground()
            } else {
                isDarkTheme
            }
            小欧欧Theme(
                darkTheme = effectiveDark,
                accentSeed = accentSeed,
                fontScale = settingsViewModel.fontScalePercent.collectAsState().value / 100f
            ) {
                // 仅首次安装后的第一次打开展示品牌页；之后直接进首页，不做任何等待
                var showSplash by remember { mutableStateOf(isFirstRunShowSplash) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    if (isFirstRunShowSplash) {
                        kotlinx.coroutines.delay(3000L)
                        showSplash = false
                    }
                }

                // 喂奶提醒：每次喂奶记录或设置变化后，重排一次「下次喂奶」通知。
                // 用 HomeViewModel 的 latestFeeding 作为触发点，覆盖瓶喂/亲喂/挤奶/修改。
                val latestFeedingForReminder by homeViewModel.latestFeeding.collectAsState()
                val feedReminderOn by settingsViewModel.feedReminderEnabled.collectAsState()
                val feedReminderMinutes by settingsViewModel.feedReminderMinutes.collectAsState()
                val appContext = LocalContext.current.applicationContext
                androidx.compose.runtime.LaunchedEffect(
                    latestFeedingForReminder?.timestamp,
                    feedReminderOn,
                    feedReminderMinutes
                ) {
                    com.example.xiaoouou.worker.FeedReminderScheduler.refresh(
                        appContext,
                        settingsRepository,
                        latestFeedingForReminder?.timestamp
                    )
                }

                // 点通知进来 → 直接落到记录页，妈妈不用再找入口
                val routeFromNotification by pendingRoute.collectAsState()

                val accentColor = MaterialTheme.colorScheme.primary.toArgb()
                val reminderContext = LocalContext.current
                val reminderViewModel = remember {
                    ReminderViewModel(
                        database.reminderItemDao(),
                        reminderContext,
                        accentColor
                    )
                }
                // 六个主页面支持左右滑动切换
                val tabs = remember { listOf("home", "history", "diary", "reminder", "knowledge", "settings") }
                val pagerState = androidx.compose.foundation.pager.rememberPagerState(
                    initialPage = 0
                ) { tabs.size }
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                // 记录页由大加号/首页圆钮打开，作为覆盖层而不是 pager 的一页
                var recordTab by remember { mutableStateOf<Int?>(null) }

                // 局域网同步页：整页覆盖
                var showLanSync by remember { mutableStateOf(false) }
                // 首页自定义页：整页覆盖
                var showHomeCustomize by remember { mutableStateOf(false) }

                // 记录页是否要直接定位到录入卡片（首页卡片进入时为 true）
                var focusRecordEntry by remember { mutableStateOf(false) }

                // 通知带过来的 route 在 recordTab 声明之后再消费
                androidx.compose.runtime.LaunchedEffect(routeFromNotification) {
                    val r = routeFromNotification
                    if (r != null) {
                        if (r == com.example.xiaoouou.worker.ROUTE_RECORD) {
                            recordTab = 0
                        }
                        pendingRoute.value = null
                    }
                }

                // 大加号需要能「唤醒」各页面自身的编辑弹窗
                var diaryEditorSignal by remember { mutableIntStateOf(0) }
                var reminderAddSignal by remember { mutableIntStateOf(0) }
                var showExitDialog by remember { mutableStateOf(false) }

                // 进行中的喂奶：退出提示里要告知用户计时仍在后台继续
                val ongoingFeeding by recordViewModel.ongoingFeeding.collectAsState()

                // 当前宝宝档案（用于引导页判断与头部展示）
                val children by settingsViewModel.allChildren.collectAsState()
                val currentChildId by settingsViewModel.currentChildId.collectAsState()
                val currentChild = remember(children, currentChildId) {
                    children.firstOrNull { it.id == currentChildId } ?: children.firstOrNull()
                }
                // 昵称为空 = 还没填过资料，先走引导页
                val needOnboarding = currentChild == null || currentChild!!.nickname.isBlank()
                var showProfileDialog by remember { mutableStateOf(false) }

                val currentRoute = if (recordTab != null) "record" else tabs[pagerState.currentPage]

                // 记录页是覆盖层：在它打开时点底栏，必须先把覆盖层关掉，
                // 否则只是切了 pager 的页、界面上仍然是记录页，user 会觉得「点了没反应」。
                var pendingPage by remember { mutableStateOf<Int?>(null) }

                fun goToRoute(route: String) {
                    val idx = tabs.indexOf(route)
                    if (idx < 0) return
                    if (recordTab != null) {
                        recordTab = null
                        // pager 这时还没参与布局，直接 animate 会失败，先记下目标页
                        pendingPage = idx
                    } else {
                        scope.launch { pagerState.animateScrollToPage(idx) }
                    }
                }

                // 覆盖层关掉、pager 重新参与布局后再真正翻页
                androidx.compose.runtime.LaunchedEffect(pendingPage, recordTab) {
                    val target = pendingPage
                    if (target != null && recordTab == null) {
                        pagerState.scrollToPage(target)
                        pendingPage = null
                    }
                }

                // 返回键 / 侧滑返回：按「最上层先关」的顺序处理
                //   首页自定义 → 同步页 → 记录页 → 非首页回首页 → 首页才问退出
                BackHandler {
                    when {
                        showHomeCustomize -> showHomeCustomize = false
                        showLanSync -> showLanSync = false
                        recordTab != null -> recordTab = null
                        pagerState.currentPage != 0 ->
                            scope.launch { pagerState.animateScrollToPage(0) }
                        else -> showExitDialog = true
                    }
                }

                if (showExitDialog) {
                    AlertDialog(
                        onDismissRequest = { showExitDialog = false },
                        title = { Text("退出小欧欧？") },
                        text = {
                            Text(
                                buildString {
                                    append("确定要退出到桌面吗？")
                                    if (ongoingFeeding != null) {
                                        append("\n\n")
                                        append("提示：喂奶计时不会停止，下次打开会接着算。")
                                    }
                                }
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showExitDialog = false
                                    finish()
                                }
                            ) { Text("退出") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showExitDialog = false }) { Text("继续使用") }
                        }
                    )
                }

                Box(Modifier.fillMaxSize()) {
                Scaffold(bottomBar = {
                    // 引导页期间不显示底部导航，先把资料填完；同步页整页覆盖，也隐藏
                    if (!needOnboarding && !showLanSync && !showHomeCustomize) {
                        XiaoOuBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = { route -> goToRoute(route) },
                        onFabClick = {
                            when {
                                recordTab != null -> Unit
                                currentRoute == "diary" -> diaryEditorSignal++
                                currentRoute == "reminder" -> reminderAddSignal++
                                else -> {
                                    // 大加号：打开记录页但停在顶部，不强制滚动
                                    focusRecordEntry = false
                                    recordTab = 0
                                }
                            }
                        }
                    )
                    }
                }) { padding ->
                    AppBackground(
                        theme = childTheme,
                        isDark = isDarkTheme,
                        modifier = Modifier.fillMaxSize().padding(padding)
                    ) {
                        if (needOnboarding) {
                            OnboardingScreen(
                                child = currentChild
                            ) { nickname, gender, birthDate, avatar ->
                                val existing = currentChild
                                if (existing != null) {
                                    settingsViewModel.saveChildProfile(
                                        existing.id, nickname, gender, birthDate, avatar
                                    )
                                } else {
                                    // 删除最后一个宝宝后会回到引导页，这里必须能新建
                                    settingsViewModel.createChildProfile(
                                        nickname, gender, birthDate, avatar
                                    )
                                }
                            }
                        } else if (showHomeCustomize) {
                            HomeCustomizeScreen(
                                homeViewModel,
                                onBack = { showHomeCustomize = false }
                            )
                        } else if (showLanSync) {
                            SyncScreen(
                                syncViewModel,
                                onBack = { showLanSync = false }
                            )
                        } else if (recordTab != null) {
                            androidx.compose.runtime.key(recordTab) {
                                RecordScreen(
                                    recordViewModel,
                                    initialTab = recordTab ?: -1,
                                    // 从首页卡片进来：直接定位到录入卡片
                                    scrollToEntry = focusRecordEntry
                                )
                            }
                        } else {
                            androidx.compose.foundation.pager.HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                when (tabs[page]) {
                                    "home" -> HomeScreen(
                                        homeViewModel,
                                        onOpenRecord = { tab ->
                                            // 首页卡片：直达录入卡片
                                            focusRecordEntry = true
                                            recordTab = tab
                                        },
                                        onOpenProfile = { showProfileDialog = true },
                                        onOpenReminders = { goToRoute("reminder") },
                                        ongoingFeeding = ongoingFeeding,
                                        onStartFeeding = {
                                            // 沿用二级页逻辑：上次是亲喂就继续亲喂，否则走瓶喂
                                            val lastType = ongoingFeeding?.type
                                            if (lastType == "left" || lastType == "right") {
                                                recordViewModel.startFeeding("left")
                                            } else {
                                                recordViewModel.startFeeding("bottle")
                                            }
                                        },
                                        onPauseFeeding = { recordViewModel.pauseFeeding() },
                                        onResumeFeeding = { recordViewModel.resumeFeeding() },
                                        onSwitchSide = {
                                            val cur = ongoingFeeding?.type
                                            recordViewModel.switchFeedingSide(
                                                if (cur == "left") "right" else "left"
                                            )
                                        },
                                        onOpenSync = { showLanSync = true },
                                        onOpenHomeCustomize = { showHomeCustomize = true },
                                        onFinishFeeding = {
                                            // 记住 id 和类型，结束后弹「本次喂奶」补全
                                            val f = ongoingFeeding
                                            recordViewModel.finishFeeding(null)
                                            if (f != null) {
                                                pendingAskType.value = f.type
                                                pendingAskAmount.value = f.id
                                            }
                                        }
                                    )
                                    "history" -> HistoryScreen(historyViewModel, recordViewModel)
                                    "diary" -> DiaryScreen(
                                        diaryViewModel,
                                        openEditorSignal = diaryEditorSignal,
                                        onSignalHandled = { diaryEditorSignal = 0 }
                                    )
                                    "reminder" -> ReminderScreen(
                                        reminderViewModel,
                                        openAddSignal = reminderAddSignal,
                                        birthDate = currentChild?.birthDate,
                                        onSignalHandled = { reminderAddSignal = 0 }
                                    )
                                    "knowledge" -> KnowledgeScreen(
                                        remember { KnowledgeRepository() }
                                    )
                                    else -> SettingsScreen(
                                        settingsViewModel,
                                        onOpenKnowledge = { goToRoute("knowledge") },
                                        onOpenLanSync = { showLanSync = true }
                                    )
                                }
                            }
                        }
                    }
                }

                // 宝宝档案编辑弹窗（首页头像点开）
                if (showProfileDialog && currentChild != null) {
                    var confirmDelete by remember { mutableStateOf(false) }
                    AlertDialog(
                        onDismissRequest = { showProfileDialog = false },
                        title = { Text("宝宝档案") },
                        text = {
                            com.example.xiaoouou.ui.BabyProfileForm(
                                initial = currentChild,
                                onSave = { nickname, gender, birthDate, avatar ->
                                    settingsViewModel.saveChildProfile(
                                        currentChild!!.id, nickname, gender, birthDate, avatar
                                    )
                                    showProfileDialog = false
                                },
                                onDelete = { confirmDelete = true }
                            )
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { showProfileDialog = false }) { Text("关闭") }
                        }
                    )
                    if (confirmDelete) {
                        AlertDialog(
                            onDismissRequest = { confirmDelete = false },
                            title = { Text("删除宝宝？") },
                            text = { Text("会同时删除 ta 名下的所有记录，且无法恢复。") },
                            confirmButton = {
                                Button(onClick = {
                                    confirmDelete = false
                                    showProfileDialog = false
                                    settingsViewModel.deleteChild(currentChild!!)
                                }) { Text("删除") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
                            }
                        )
                    }
                }

                // 奶瓶和亲喂都在通知栏显示计时；睡眠不推。
                // 超过 1 小时只显示到分钟，避免一长串秒数。
                val ongoingSleepNow by recordViewModel.ongoingSleep.collectAsState()
                androidx.compose.runtime.LaunchedEffect(
                    ongoingFeeding?.id,
                    ongoingFeeding?.pausedAt,
                    ongoingFeeding?.type
                ) {
                    val feeding = ongoingFeeding
                    val isFeeding = feeding != null &&
                        (feeding.type == "bottle" || feeding.type == "left" ||
                            feeding.type == "right" || feeding.type == "breast")
                    if (!isFeeding) {
                        com.example.xiaoouou.worker.cancelTimerNotification(appContext)
                        return@LaunchedEffect
                    }
                    while (true) {
                        val now = System.currentTimeMillis()
                        val paused = feeding!!.pausedAt > 0L
                        val totalSec = feeding.liveElapsedSec(now)
                        val timeText = if (totalSec >= 3600) {
                            val h = totalSec / 3600
                            val m = (totalSec % 3600) / 60
                            "${h}小时${String.format(java.util.Locale.CHINA, "%02d", m)}分"
                        } else {
                            String.format(
                                java.util.Locale.CHINA,
                                "%02d:%02d",
                                totalSec / 60,
                                totalSec % 60
                            )
                        }
                        val isBreast = feeding.type != "bottle"
                        val sideText = when (feeding.type) {
                            "left" -> "左侧"
                            "right" -> "右侧"
                            else -> null
                        }
                        val title = when {
                            !isBreast -> if (paused) "瓶喂计时中（已暂停）" else "瓶喂计时中"
                            else -> {
                                val base = "亲喂计时中 · $sideText"
                                if (paused) "$base（已暂停）" else base
                            }
                        }
                        com.example.xiaoouou.worker.showTimerNotification(
                            appContext,
                            title,
                            now - totalSec * 1000L,
                            content = if (paused) "已暂停 · 已计时 $timeText"
                            else "已计时 $timeText · 点开可操作",
                            paused = paused,
                            feedingId = feeding.id,
                            allowPause = true,
                            switchLabel = if (isBreast) {
                                if (feeding.type == "left") "切到右侧" else "切到左侧"
                            } else null
                        )
                        kotlinx.coroutines.delay(1000L)
                    }
                }

                // 5.1：新装且没有任何喂奶记录时，问一句要不要导入旧数据
                var showImportPrompt by remember { mutableStateOf(false) }
                androidx.compose.runtime.LaunchedEffect(currentChild?.id, needOnboarding) {
                    if (currentChild == null || needOnboarding) return@LaunchedEffect
                    if (settingsRepository.isImportPromptShown()) return@LaunchedEffect
                    // 等记录加载完再判断，避免误弹
                    kotlinx.coroutines.delay(1500L)
                    if (recordViewModel.feedings.value.isEmpty()) {
                        showImportPrompt = true
                    } else {
                        settingsRepository.markImportPromptShown()
                    }
                }
                if (showImportPrompt) {
                    AlertDialog(
                        onDismissRequest = {
                            showImportPrompt = false
                            scope.launch { settingsRepository.markImportPromptShown() }
                        },
                        title = { Text("要不要先导入之前的记录？") },
                        text = {
                            Text(
                                "如果之前用宝宝树、亲宝宝或在表格里记过喂奶，" +
                                    "可以在「设置 → 数据迁移」里导入 CSV，历史数据就能接着看趋势。"
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showImportPrompt = false
                                scope.launch { settingsRepository.markImportPromptShown() }
                                goToRoute("settings")
                            }) { Text("去导入") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showImportPrompt = false
                                scope.launch { settingsRepository.markImportPromptShown() }
                            }) { Text("跳过") }
                        }
                    )
                }

                // 通知里点「结束」后会带一个 id 进来，弹窗问奶量
                val askAmountId by pendingAskAmount.collectAsState()
                if (askAmountId != null) {
                    // 结束后补全「本次喂奶情况」：瓶喂/亲喂 + 母乳/奶粉 + 奶量
                    var isBottle by remember(askAmountId) {
                        mutableStateOf(pendingAskType.value != "left" && pendingAskType.value != "right")
                    }
                    var formula by remember(askAmountId) { mutableStateOf(false) }
                    var mlText by remember(askAmountId) { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { pendingAskAmount.value = null },
                        title = { Text("本次喂奶") },
                        text = {
                            Column {
                                Text("补充一下这次是怎么喂的（和记录页一致）")
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    KindChip("瓶喂", isBottle) { isBottle = true }
                                    Spacer(Modifier.width(8.dp))
                                    KindChip("亲喂", !isBottle) { isBottle = false }
                                }
                                if (isBottle) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        KindChip("母乳", !formula) { formula = false }
                                        Spacer(Modifier.width(8.dp))
                                        KindChip("奶粉", formula) { formula = true }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    androidx.compose.material3.OutlinedTextField(
                                        value = mlText,
                                        onValueChange = { mlText = it },
                                        label = { Text("奶量 (ml)") },
                                        singleLine = true,
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                        )
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val id = askAmountId!!
                                val ml = mlText.toIntOrNull()
                                pendingAskAmount.value = null
                                recordViewModel.updateFeedingDetail(
                                    id,
                                    isBottle,
                                    if (isBottle) (if (formula) "formula" else "breastmilk") else null,
                                    if (isBottle) ml else null
                                )
                            }) { Text("保存") }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingAskAmount.value = null }) { Text("跳过") }
                        }
                    )
                }

                // 自动同步提醒：同一 WiFi 下用满 1 分钟，发现「同步过的手机」就问一句
                val autoPrompt by syncViewModel.autoPrompt.collectAsState()
                val autoRunning by syncViewModel.autoRunning.collectAsState()
                val autoProgress by syncViewModel.progress.collectAsState()
                val autoResult by syncViewModel.autoResult.collectAsState()

                androidx.compose.runtime.LaunchedEffect(autoResult) {
                    val msg = autoResult ?: return@LaunchedEffect
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        msg,
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    syncViewModel.consumeAutoResult()
                }

                val promptDevice = autoPrompt
                if (promptDevice != null && !needOnboarding && !showLanSync && !showSplash && !autoRunning) {
                    AlertDialog(
                        onDismissRequest = { syncViewModel.dismissAutoPrompt() },
                        title = { Text("要和另一台手机同步吗？") },
                        text = {
                            Text(
                                "「${promptDevice.serviceName}」也在同一个 WiFi，\n" +
                                    "而且你们之前同步过。\n\n" +
                                    "现在同步会把两台手机的记录合并（只补充对方没有的，不会覆盖本机数据）。"
                            )
                        },
                        confirmButton = {
                            Button(onClick = { syncViewModel.acceptAutoPrompt() }) {
                                Text("开始同步")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { syncViewModel.dismissAutoPrompt() }) {
                                Text("不用了")
                            }
                        }
                    )
                }

                // 自动同步进行中：别再叠一个页面，就地显示进度
                if (autoRunning) {
                    AlertDialog(
                        onDismissRequest = { /* 同步中不让点外面关掉 */ },
                        title = { Text("正在同步…") },
                        text = {
                            Column {
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { autoProgress.percent / 100f },
                                    modifier = Modifier.fillMaxWidth().height(8.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${autoProgress.label}${
                                        if (autoProgress.detail.isNotBlank()) " · ${autoProgress.detail}" else ""
                                    }　${autoProgress.percent}%",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "同步期间请两台手机都停在这个界面附近",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        confirmButton = {}
                    )
                }

                // 同步后自动查到的疑似重复：让用户一眼看到并一键合并（不自动删）
                val dupList by syncViewModel.syncedDuplicates.collectAsState()
                if (!dupList.isNullOrEmpty()) {
                    val items = dupList ?: emptyList()
                    AlertDialog(
                        onDismissRequest = { syncViewModel.dismissSyncedDuplicates() },
                        title = { Text("发现 ${items.size} 组疑似重复") },
                        text = {
                            Column(
                                Modifier
                                    .height(320.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    "同步带进来两条几乎一样的记录。合并会保留较早的一条，" +
                                        "另一条标记删除（两台手机同时生效，数据不会真的丢）。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                val dupFmt = java.text.SimpleDateFormat("M月d日 HH:mm")
                                items.forEach { c ->
                                    Text(
                                        "${dupFmt.format(java.util.Date(c.timestamp))} · " +
                                            "${c.keepLabel}  ↔  ${c.dropLabel}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = { syncViewModel.mergeAllSyncedDuplicates() }) {
                                Text("全部合并")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { syncViewModel.dismissSyncedDuplicates() }) {
                                Text("我自己看")
                            }
                        }
                    )
                }

                // 启动页盖在整个界面之上（含底部导航），到时间后淡出露出首页
                if (showSplash) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        com.example.xiaoouou.ui.SplashScreen()
                    }
                }
                }
            }
        }
    }
    override fun onStart() {
        super.onStart()
        // 回到前台：如果以前同步过手机，1 分钟后主动问一句要不要同步
        if (::syncViewModel.isInitialized) syncViewModel.startForegroundWatch()
    }

    override fun onStop() {
        if (::syncViewModel.isInitialized) syncViewModel.stopForegroundWatch()
        super.onStop()
    }
}

/**
 * 全应用背景层：优先显示当前宝宝设置的自定义背景图，
 * 其次自定义背景色，最后回落到主题背景色。
 *
 * 背景图会覆盖一层蒙版，保证卡片与文字在任何图片上都能看清。
 */
@Composable
private fun AppBackground(
    theme: com.example.xiaoouou.data.ChildTheme,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val fallback = MaterialTheme.colorScheme.background
    Box(modifier) {
        when {
            theme.bgImagePath.isNotBlank() -> {
                coil.compose.AsyncImage(
                    model = java.io.File(theme.bgImagePath),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            if (isDark) Color.Black.copy(alpha = 0.45f)
                            else Color.White.copy(alpha = 0.42f)
                        )
                )
            }
            theme.bgColor != 0 -> {
                Box(Modifier.fillMaxSize().background(Color(theme.bgColor)))
            }
            else -> {
                Box(Modifier.fillMaxSize().background(fallback))
            }
        }
        content()
    }
}

/** 弹窗里的小选择块：瓶喂 / 亲喂 / 母乳 / 奶粉。 */
@androidx.compose.runtime.Composable
private fun KindChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val accent = com.example.xiaoouou.ui.theme.PeachPinkDeep
    Box(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(
                if (selected) accent else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
