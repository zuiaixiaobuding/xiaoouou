package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 喂奶记录。
 *
 * 支持两种录入方式：
 * 1. 计时喂奶：点「开始喂奶」记录 [startTime]，点「结束喂奶」记录 [endTime]。
 *    亲喂时可在左/右侧之间来回切换，两侧时长分别累计到
 *    [leftDurationSec] / [rightDurationSec]；[lastSwitchAt] 记录当前这一侧
 *    是从什么时刻开始计时的，用于切换/结束时把本段时长累加到对应侧。
 * 2. 快捷补记：直接填奶量与时间，此时 endTime 为 0，表示「瞬时完成」。
 */
@Entity(
    tableName = "feedings",
    foreignKeys = [
        ForeignKey(
            entity = Child::class,
            parentColumns = ["id"],
            childColumns = ["childId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("childId"), Index("timestamp")]
)
class Feeding(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val childId: Long,
    val timestamp: Long,
    val type: String,
    val amountMl: Int? = null,
    val leftDurationSec: Int? = null,
    val rightDurationSec: Int? = null,
    /** 开始喂奶时刻；0 表示旧数据或未记录。 */
    val startTime: Long = 0L,
    /** 结束喂奶时刻；0 表示进行中。 */
    val endTime: Long = 0L,
    /** 当前这一侧开始计时的时刻（仅计时中有意义）。 */
    val lastSwitchAt: Long = 0L,
    /** 暂停时刻；0 表示没暂停。 */
    val pausedAt: Long = 0L,
    /** 累计已计时的秒数（暂停时冻结在这里）。 */
    val elapsedSec: Int = 0,
    /**
     * 跨设备同步用的唯一标识。
     *
     * 不能用自增 id 做去重：两台手机各自自增，id 会撞车。
     * 也不能用时间戳：同一分钟两台手机各记一次是正常的。
     */
    val syncId: String = java.util.UUID.randomUUID().toString(),
    /**
     * 奶的种类，只对瓶喂有意义：
     * "breastmilk" = 挤出来的母乳， "formula" = 配方奶粉。
     *
     * 业务规则：母乳可以亲喂也可以瓶喂，奶粉只能瓶喂。
     * 亲喂/挤奶记录一定是母乳，旧数据没有这个字段时按母乳处理。
     */
    val milkType: String? = null,

    /** 软删除（tombstone）：由同步 op 传播，物理行保留，界面按 deleted=0 过滤。 */
    @androidx.room.ColumnInfo(name = "deleted", defaultValue = "0")
    val deleted: Boolean = false
) {
    fun isOngoing(): Boolean = startTime > 0L && endTime <= 0L

    /** 是否处于暂停中。 */
    fun isPaused(): Boolean = isOngoing() && pausedAt > 0L

    /** 当前已计时秒数（暂停时冻结，计时中实时累加）。 */
    fun liveElapsedSec(now: Long): Int {
        if (!isOngoing()) return elapsedSec
        if (pausedAt > 0L) return elapsedSec
        val resumeAt = if (lastSwitchAt > 0L) lastSwitchAt else startTime
        return elapsedSec + ((now - resumeAt) / 1000L).toInt().coerceAtLeast(0)
    }

    /** 是否奶粉（只有瓶喂可能是奶粉）。 */
    fun isFormula(): Boolean = milkType == "formula"

    /** 本次喂奶总时长（秒）。 */
    fun totalSeconds(): Int = (leftDurationSec ?: 0) + (rightDurationSec ?: 0)

    /**
     * 列表里展示用的时长（秒）。
     *
     * 老数据/被「修改」过的记录常常只有 startTime 与 endTime，没有累计秒数
     * （瓶喂计时结束时也不会往左右侧累加），所以这里补一层回退：
     * 先看累计秒数，没有再按「结束 - 开始」算。这样补记、计时、修改三种来源
     * 在记录页都能显示同一个时长。
     */
    fun displayDurationSec(): Int {
        val stored = totalSeconds()
        if (stored > 0) return stored
        if (endTime > startTime && startTime > 0L) {
            return ((endTime - startTime) / 1000L).toInt().coerceAtLeast(0)
        }
        return 0
    }

    /**
     * 已累计的某一侧时长（秒），含当前仍在进行中的那一段。
     * @param side "left" 或 "right"
     * @param now 当前时刻
     */
    fun secondsFor(side: String, now: Long): Int {
        val base = if (side == "right") rightDurationSec ?: 0 else leftDurationSec ?: 0
        if (!isOngoing() || isPaused() || type != side) return base
        val segStart = if (lastSwitchAt > 0L) lastSwitchAt else startTime
        val live = ((now - segStart) / 1000L).toInt().coerceAtLeast(0)
        return base + live
    }

    /** 只改计时相关字段，其余保持原样。 */
    fun copyFields(
        elapsedSec: Int = this.elapsedSec,
        pausedAt: Long = this.pausedAt,
        lastSwitchAt: Long = this.lastSwitchAt,
        endTime: Long = this.endTime
    ): Feeding = Feeding(
        id = id,
        childId = childId,
        timestamp = timestamp,
        type = type,
        amountMl = amountMl,
        leftDurationSec = leftDurationSec,
        rightDurationSec = rightDurationSec,
        startTime = startTime,
        endTime = endTime,
        lastSwitchAt = lastSwitchAt,
        pausedAt = pausedAt,
        elapsedSec = elapsedSec,
        // 暂停 / 继续 / 切换侧都要沿用同一个 syncId，否则局域网同步会把
        // 同一条记录当成两条（去重只认 syncId）
        syncId = syncId,
        milkType = milkType
    )
}
