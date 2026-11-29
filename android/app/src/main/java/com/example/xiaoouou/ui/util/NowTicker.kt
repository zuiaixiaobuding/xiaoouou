// 文件路径：app/src/main/java/com/example/xiaoouou/ui/util/NowTicker.kt
package com.example.xiaoouou.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

/**
 * 一个会自己走的「当前时间」。
 *
 * 两件事：
 * 1. 每隔 [intervalMs] 刷新一次，让「距上次喂奶 X 小时」这类相对时间自动变化；
 * 2. 回到前台（ON_RESUME）时立刻刷新一次 —— 用户从后台/桌面回来，
 *    或者上滑把 App 推到后台再点回来，时间不会停在离开那一刻。
 */
@Composable
fun rememberNowTicker(intervalMs: Long = 30_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(intervalMs)
            now = System.currentTimeMillis()
        }
    }
    return now
}
