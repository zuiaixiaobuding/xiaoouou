package com.example.xiaoouou.data

import android.util.Log
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.SleepRecord

/**
 * 启动时的数据自愈。
 *
 * 起因：备份恢复 / 同步包导入时，把「没填开始时间」的瞬时记录（挤奶、补记）
 * 还原成了 startTime=时间戳、endTime=0 —— 于是首页冒出一个「正在喂奶中 37 小时」，
 * 时间轴里挤奶还显示「23:24 → 12:44」这种跨天跨度，用户得一条条点「结束」。
 *
 * 这里只修「明显不合理」的数据，正常计时中的记录不动：
 * 1. 挤奶：清掉开始/结束时间（挤奶本来就没有时长概念）；
 * 2. 非挤奶的进行中记录：开始超过 6 小时就按已累计时长收尾；
 * 3. 睡眠：开始超过 24 小时的「仍在睡」按已记录时长收尾。
 */
object DataRepair {

    private const val TAG = "DataRepair"

    /** 喂奶计时最多认 6 小时；超过就是脏数据。 */
    private const val MAX_ONGOING_FEED_MS = 6L * 60 * 60 * 1000

    /** 睡眠最多认 24 小时。 */
    private const val MAX_ONGOING_SLEEP_MS = 24L * 60 * 60 * 1000

    suspend fun run(db: BabyDatabase) {
        val now = System.currentTimeMillis()
        var fixed = 0

        try {
            db.feedingDao().allForSync().forEach { f ->
                val isPump = f.type == "pump"
                val hasSpan = f.startTime > 0L || f.endTime > 0L
                if (isPump && hasSpan) {
                    db.feedingDao().insert(f.copyWithSpan(start = 0L, end = 0L, lastSwitch = 0L))
                    fixed++
                } else if (!isPump && f.startTime > 0L && f.endTime <= 0L &&
                    now - f.startTime > MAX_ONGOING_FEED_MS
                ) {
                    val end = (f.startTime + f.elapsedSec * 1000L).coerceIn(f.startTime, now)
                    db.feedingDao().insert(f.copyWithSpan(start = f.startTime, end = end, lastSwitch = 0L))
                    fixed++
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "repair feedings failed", t)
        }

        try {
            db.sleepDao().allForSync().forEach { s ->
                if (s.endTime <= 0L && s.startTime > 0L &&
                    now - s.startTime > MAX_ONGOING_SLEEP_MS
                ) {
                    val end = (s.startTime + s.durationMinutes * 60_000L).coerceIn(s.startTime, now)
                    db.sleepDao().insert(
                        SleepRecord(
                            id = s.id,
                            childId = s.childId,
                            timestamp = s.timestamp,
                            durationMinutes = s.durationMinutes,
                            startTime = s.startTime,
                            endTime = end,
                            note = s.note,
                            syncId = s.syncId
                        )
                    )
                    fixed++
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "repair sleeps failed", t)
        }

        // 日记里指向「另一台手机的路径」会显示成「媒体不可用」的灰块：
        // 只保留本机真的存在的文件，一个都不剩就清空。
        try {
            db.diaryEntryDao().allForSync().forEach { e ->
                val raw = e.mediaPaths ?: return@forEach
                val kept = raw.split("|")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && java.io.File(it).exists() }
                val joined = kept.takeIf { it.isNotEmpty() }?.joinToString("|")
                if (joined != raw) {
                    db.diaryEntryDao().updateMediaPaths(e.syncId, joined)
                    fixed++
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "repair diary media failed", t)
        }

        try {
            db.diaperRecordDao().allForSync().forEach { d ->
                val p = d.photoPath ?: return@forEach
                if (p.isNotBlank() && !java.io.File(p).exists()) {
                    db.diaperRecordDao().updatePhotoPath(d.syncId, null)
                    fixed++
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "repair diaper photo failed", t)
        }

        if (fixed > 0) Log.d(TAG, "repaired $fixed records")
    }
}

/** 复制一条喂奶记录，只改开始/结束/切侧时刻，其余字段（含 syncId）保持原样。 */
private fun Feeding.copyWithSpan(start: Long, end: Long, lastSwitch: Long): Feeding = Feeding(
    id = id,
    childId = childId,
    timestamp = timestamp,
    type = type,
    amountMl = amountMl,
    leftDurationSec = leftDurationSec,
    rightDurationSec = rightDurationSec,
    startTime = start,
    endTime = end,
    lastSwitchAt = lastSwitch,
    pausedAt = 0L,
    elapsedSec = elapsedSec,
    syncId = syncId,
    milkType = milkType
)
