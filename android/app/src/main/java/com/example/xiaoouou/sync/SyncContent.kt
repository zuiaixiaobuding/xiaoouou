// 文件路径：app/src/main/java/com/example/xiaoouou/sync/SyncContent.kt
package com.example.xiaoouou.sync

/**
 * 同步时可以勾选的内容。
 *
 * key 和同步 JSON 里的数组名一致，收发两边共用，避免两套叫法。
 */
object SyncContent {

    const val FEEDING = "feedings"
    const val SLEEP = "sleeps"
    const val DIAPER = "diapers"
    const val WEIGHT = "weights"
    const val DIARY = "diary"
    const val REMINDER = "reminders"
    const val HEALTH = "health"
    const val MEDIA = "media"

    val ALL: Set<String> = linkedSetOf(
        FEEDING, SLEEP, DIAPER, WEIGHT, DIARY, REMINDER, HEALTH, MEDIA
    )

    /** 界面上的勾选项：key → 显示名。 */
    val OPTIONS: List<Pair<String, String>> = listOf(
        FEEDING to "喂奶",
        SLEEP to "睡眠",
        DIAPER to "便便",
        WEIGHT to "成长",
        DIARY to "日记",
        REMINDER to "提醒",
        HEALTH to "健康",
        MEDIA to "图片/视频"
    )
}
