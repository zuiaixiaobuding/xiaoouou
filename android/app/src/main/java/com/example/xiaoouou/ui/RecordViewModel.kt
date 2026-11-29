package com.example.xiaoouou.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.ChildBootstrap
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.data.dao.ChildDao
import com.example.xiaoouou.data.dao.DiaperRecordDao
import com.example.xiaoouou.data.dao.FeedingDao
import com.example.xiaoouou.data.dao.HealthDao
import com.example.xiaoouou.data.dao.SleepDao
import com.example.xiaoouou.data.dao.WeightDao
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecordRow(
    val id: Long,
    val kind: String,
    val timestamp: Long,
    val title: String,
    val detail: String
)

class RecordViewModel(
    private val feedingDao: FeedingDao,
    private val weightDao: WeightDao,
    private val sleepDao: SleepDao,
    private val diaperRecordDao: DiaperRecordDao,
    private val healthDao: HealthDao,
    private val settingsRepository: SettingsRepository,
    private val childDao: ChildDao
) : ViewModel() {

    private val _healthRecords = MutableStateFlow<List<HealthRecord>>(emptyList())
    val healthRecords: StateFlow<List<HealthRecord>> = _healthRecords.asStateFlow()

    private val _feedings = MutableStateFlow<List<Feeding>>(emptyList())
    val feedings: StateFlow<List<Feeding>> = _feedings.asStateFlow()

    private val _sleeps = MutableStateFlow<List<SleepRecord>>(emptyList())
    val sleeps: StateFlow<List<SleepRecord>> = _sleeps.asStateFlow()

    private val _diapers = MutableStateFlow<List<DiaperRecord>>(emptyList())
    val diapers: StateFlow<List<DiaperRecord>> = _diapers.asStateFlow()

    private val _weights = MutableStateFlow<List<Weight>>(emptyList())
    /** 成长历史（体重/身高）。 */
    val weights: StateFlow<List<Weight>> = _weights.asStateFlow()

    /** 进行中的睡眠（尚未点清醒）。 */
    val ongoingSleep: StateFlow<SleepRecord?> = _sleeps
        .map { list -> list.firstOrNull { it.isOngoing() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private suspend fun ensureChildId(): Long =
        ChildBootstrap.ensure(childDao, settingsRepository)

    init {
        viewModelScope.launch {
            settingsRepository.currentChildIdFlow.collect { childId ->
                launch { healthDao.observeByChild(childId).collect { _healthRecords.value = it } }
                launch { feedingDao.observeByChild(childId).collect { _feedings.value = it } }
                launch { sleepDao.observeByChild(childId).collect { _sleeps.value = it } }
                launch { diaperRecordDao.observeByChild(childId).collect { _diapers.value = it } }
                launch { weightDao.observeByChild(childId).collect { _weights.value = it } }
            }
        }
    }

    // ---------- 健康 ----------

    fun saveTemperature(temp: Float, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            healthDao.insert(
                HealthRecord(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = "temp",
                    value = temp,
                    note = null
                )
            )
        }
    }

    fun saveMedicine(note: String, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            healthDao.insert(
                HealthRecord(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = "med",
                    value = 0.0f,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteHealth(record: HealthRecord) {
        viewModelScope.launch { healthDao.delete(record) }
    }

    /** 修改一条健康记录（体温值、用药备注、时间）。 */
    fun updateHealth(record: HealthRecord, value: Float, note: String?, at: Long) {
        viewModelScope.launch {
            healthDao.insert(
                HealthRecord(
                    id = record.id,
                    childId = record.childId,
                    timestamp = at,
                    type = record.type,
                    value = value,
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                    syncId = record.syncId
                )
            )
            notify("已更新健康记录")
        }
    }

    // ---------- 喂奶 ----------

    /**
     * 瓶喂补记。
     *
     * @param milkType "breastmilk"（挤出的母乳）或 "formula"（配方奶粉）。
     *        业务规则：母乳可以亲喂也可以瓶喂，奶粉只能瓶喂。
     */
    fun saveBottleFeeding(
        amountMl: Int,
        at: Long = System.currentTimeMillis(),
        milkType: String = "formula",
        startTime: Long = 0L
    ) {
        viewModelScope.launch {
            // 补记可以只填结束时间：startTime 为 0 表示「开始时间忘记了」
            val start = if (startTime in 1L..at) startTime else 0L
            val durSec = if (start > 0L) ((at - start) / 1000L).toInt() else 0
            feedingDao.insert(
                Feeding(
                    childId = ensureChildId(),
                    timestamp = if (start > 0L) start else at,
                    type = "bottle",
                    amountMl = amountMl,
                    milkType = milkType,
                    startTime = start,
                    endTime = at,
                    leftDurationSec = durSec,
                    rightDurationSec = 0
                )
            )
        }
    }

    /** 记一笔挤奶（吸奶器挤出的母乳量）。 */
    fun savePump(amountMl: Int, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            feedingDao.insert(
                Feeding(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = "pump",
                    amountMl = amountMl
                )
            )
            notify("已记录挤奶 ${amountMl}ml")
        }
    }

    fun saveBreastFeeding(leftMin: Int, rightMin: Int, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            feedingDao.insert(
                Feeding(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = "breast",
                    amountMl = null,
                    leftDurationSec = leftMin * 60,
                    rightDurationSec = rightMin * 60
                )
            )
        }
    }

    fun saveMixedFeeding(amountMl: Int, leftMin: Int, rightMin: Int, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            feedingDao.insert(
                Feeding(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = "mixed",
                    amountMl = amountMl,
                    leftDurationSec = leftMin * 60,
                    rightDurationSec = rightMin * 60
                )
            )
        }
    }

    // ---------- 喂奶计时 ----------

    /** 进行中的喂奶（已开始未结束）。 */
    val ongoingFeeding: StateFlow<Feeding?> = _feedings
        .map { list -> list.firstOrNull { it.isOngoing() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 开始喂奶计时。
     * @param type "left" / "right"（亲喂起始侧）或 "bottle"
     * 若已有进行中的喂奶则忽略，避免重叠记录。
     */
    fun startFeeding(type: String, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            if (_feedings.value.any { it.isOngoing() }) {
                notify("已在进行中的喂奶，请先结束")
                return@launch
            }
            feedingDao.insert(
                Feeding(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = type,
                    amountMl = null,
                    leftDurationSec = 0,
                    rightDurationSec = 0,
                    startTime = at,
                    endTime = 0L,
                    lastSwitchAt = at
                )
            )
            notify("开始计时")
        }
    }

    /**
     * 结束喂奶计时。
     * 结束前把最后一段（当前侧）的时长累加进对应侧，再落 endTime。
     */
    fun finishFeeding(
        amountMl: Int? = null,
        at: Long = System.currentTimeMillis(),
        milkType: String? = null
    ) {
        viewModelScope.launch {
            val ongoing = _feedings.value.firstOrNull { it.isOngoing() } ?: run {
                notify("没有进行中的喂奶")
                return@launch
            }
            val left = ongoing.secondsFor("left", at)
            val right = ongoing.secondsFor("right", at)
            // 暂停过的记录：瓶喂按时长回推结束时间，避免把暂停的空档算进去
            val effectiveEnd = if (ongoing.type == "bottle" && ongoing.elapsedSec > 0) {
                ongoing.startTime + (ongoing.liveElapsedSec(at) * 1000L)
            } else {
                at
            }
            feedingDao.insert(
                Feeding(
                    id = ongoing.id,
                    childId = ongoing.childId,
                    timestamp = ongoing.startTime,
                    type = ongoing.type,
                    amountMl = amountMl ?: ongoing.amountMl,
                    leftDurationSec = left,
                    rightDurationSec = right,
                    startTime = ongoing.startTime,
                    endTime = effectiveEnd,
                    lastSwitchAt = 0L,
                    pausedAt = 0L,
                    elapsedSec = ongoing.liveElapsedSec(at),
                    milkType = milkType ?: ongoing.milkType,
                    // 同一条记录继续沿用 syncId，否则同步时会被当成新记录
                    syncId = ongoing.syncId
                )
            )
            val totalSec = if (ongoing.type == "bottle") ongoing.liveElapsedSec(at) else left + right
            val msg = if (totalSec > 0) {
                "已结束｜${fmtDur(totalSec)}"
            } else {
                "已结束"
            }
            notify(msg)
        }
    }

    /**
     * 计时中切换左/右侧。
     * 切换瞬间把「当前这一侧」已走过的一段累加进该侧，再从此刻开始计另一侧。
     */
    fun switchFeedingSide(side: String, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val ongoing = _feedings.value.firstOrNull { it.isOngoing() } ?: return@launch
            if (ongoing.type == side) return@launch
            feedingDao.insert(
                Feeding(
                    id = ongoing.id,
                    childId = ongoing.childId,
                    timestamp = ongoing.timestamp,
                    type = side,
                    amountMl = ongoing.amountMl,
                    leftDurationSec = ongoing.secondsFor("left", at),
                    rightDurationSec = ongoing.secondsFor("right", at),
                    startTime = ongoing.startTime,
                    endTime = 0L,
                    lastSwitchAt = at,
                    syncId = ongoing.syncId
                )
            )
            notify(if (side == "right") "已切换到右侧" else "已切换到左侧")
        }
    }

    /**
     * 重置进行中的喂奶计时。
     *
     * 用于「计时中切换母乳/奶粉」：确认后这条进行中的记录直接删除，
     * 计时归零，用户切换完再重新「开始喂奶」。
     */
    /**
     * 切换奶种类时「重新计时」：先清掉当前进行中的记录，再按新类型开一段。
     *
     * 必须放在同一个协程里做，否则 startFeeding 会看到旧的 ongoing
     * 而拒绝启动（表现为切换后计时没重开）。
     */
    fun restartFeeding(type: String, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            _feedings.value.filter { it.isOngoing() }.forEach { feedingDao.delete(it) }
            feedingDao.insert(
                Feeding(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = type,
                    amountMl = null,
                    leftDurationSec = 0,
                    rightDurationSec = 0,
                    startTime = at,
                    endTime = 0L,
                    lastSwitchAt = at
                )
            )
        }
    }

    /** 暂停计时：把当前已计秒数冻结，通知栏的计时条也会停住。 */
    fun pauseFeeding(at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val ongoing = _feedings.value.firstOrNull { it.isOngoing() } ?: return@launch
            if (ongoing.pausedAt > 0L) return@launch
            feedingDao.insert(
                ongoing.copyFields(
                    elapsedSec = ongoing.liveElapsedSec(at),
                    pausedAt = at
                )
            )
            notify("计时已暂停")
        }
    }

    /** 继续计时。 */
    fun resumeFeeding(at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val ongoing = _feedings.value.firstOrNull { it.isOngoing() } ?: return@launch
            if (ongoing.pausedAt <= 0L) return@launch
            feedingDao.insert(
                ongoing.copyFields(
                    pausedAt = 0L,
                    lastSwitchAt = at
                )
            )
            notify("继续计时")
        }
    }

    fun resetOngoingFeeding() {
        viewModelScope.launch {
            val ongoing = _feedings.value.firstOrNull { it.isOngoing() } ?: return@launch
            feedingDao.delete(ongoing)
            notify("计时已重置")
        }
    }

    /**
     * 计时结束后补记奶量：只更新 amountMl，其余字段（时长/起止时间）保持不变。
     */
    /**
     * 计时结束后补全「本次喂奶情况」：瓶喂/亲喂 + 母乳/奶粉 + 奶量。
     * 写入的字段与记录页完全一致（type / milkType / amountMl），
     * 所以首页、时间轴、每日小结看到的是同一份数据。
     */
    fun updateFeedingDetail(
        feedingId: Long,
        isBottle: Boolean,
        milkType: String?,
        amountMl: Int?
    ) {
        viewModelScope.launch {
            val f = _feedings.value.firstOrNull { it.id == feedingId } ?: return@launch
            val newType = if (isBottle) {
                "bottle"
            } else {
                // 原来是右侧就保持右侧，否则算左侧
                if (f.type == "right") "right" else "left"
            }
            feedingDao.insert(
                Feeding(
                    id = f.id,
                    childId = f.childId,
                    timestamp = f.timestamp,
                    type = newType,
                    amountMl = if (isBottle) amountMl else null,
                    leftDurationSec = f.leftDurationSec,
                    rightDurationSec = f.rightDurationSec,
                    startTime = f.startTime,
                    endTime = f.endTime,
                    lastSwitchAt = f.lastSwitchAt,
                    pausedAt = f.pausedAt,
                    elapsedSec = f.elapsedSec,
                    milkType = if (isBottle) milkType else null,
                    syncId = f.syncId
                )
            )
            notify("本次喂奶已记录")
        }
    }

    fun updateFeedingAmount(feedingId: Long, amountMl: Int?) {
        viewModelScope.launch {
            val f = _feedings.value.firstOrNull { it.id == feedingId } ?: return@launch
            feedingDao.insert(
                Feeding(
                    id = f.id,
                    childId = f.childId,
                    timestamp = f.timestamp,
                    type = f.type,
                    amountMl = amountMl,
                    leftDurationSec = f.leftDurationSec,
                    rightDurationSec = f.rightDurationSec,
                    startTime = f.startTime,
                    endTime = f.endTime,
                    lastSwitchAt = f.lastSwitchAt,
                    milkType = f.milkType,
                    syncId = f.syncId
                )
            )
            notify(if (amountMl != null && amountMl > 0) "奶量已补记 ${amountMl}ml" else "已保存时长")
        }
    }

    /** 把秒数格式化成「5分20秒」/「20秒」。 */
    private fun fmtDur(sec: Int): String =
        if (sec >= 60) "${sec / 60}分${sec % 60}秒" else "${sec}秒"

    fun deleteFeeding(feeding: Feeding) {
        viewModelScope.launch { feedingDao.delete(feeding) }
    }

    /** 修改奶量与时间（保留原有类型与时长）。 */
    fun updateFeeding(feeding: Feeding, amountMl: Int?, at: Long) {
        viewModelScope.launch {
            feedingDao.insert(
                Feeding(
                    id = feeding.id,
                    childId = feeding.childId,
                    timestamp = at,
                    type = feeding.type,
                    amountMl = amountMl ?: feeding.amountMl,
                    leftDurationSec = feeding.leftDurationSec,
                    rightDurationSec = feeding.rightDurationSec,
                    startTime = feeding.startTime,
                    endTime = feeding.endTime,
                    lastSwitchAt = feeding.lastSwitchAt,
                    milkType = feeding.milkType,
                    syncId = feeding.syncId
                )
            )
        }
    }

    /**
     * 完整修改一条喂奶记录：方式、奶种类、奶量、左右时长、开始/结束时间都能改。
     *
     * @param type bottle / breast / pump
     * @param startTime 开始时刻；0 表示这条记录没有计时信息
     * @param endTime 结束时刻；0 表示未结束
     */
    fun updateFeedingFull(
        feeding: Feeding,
        type: String,
        milkType: String?,
        amountMl: Int?,
        leftMinutes: Int,
        rightMinutes: Int,
        startTime: Long,
        endTime: Long
    ) {
        viewModelScope.launch {
            // 亲喂/挤奶不可能是奶粉，这里兜一道，避免脏数据
            val safeMilk = when {
                type == "bottle" -> milkType ?: "formula"
                else -> "breastmilk"
            }
            feedingDao.insert(
                Feeding(
                    id = feeding.id,
                    childId = feeding.childId,
                    // 列表排序用的时间点：优先按开始时间，其次保持原值
                    timestamp = if (startTime > 0L) startTime else feeding.timestamp,
                    type = type,
                    amountMl = if (type == "bottle" || type == "pump") amountMl else null,
                    // 瓶喂也把时长落进累计字段：只改时间不改时长，会让「修改」后的
                    // 记录在记录页、时间轴上都没有时长可显示
                    leftDurationSec = when (type) {
                        "breast" -> leftMinutes * 60
                        "bottle" -> if (endTime > startTime) {
                            ((endTime - startTime) / 1000L).toInt()
                        } else 0
                        else -> 0
                    },
                    rightDurationSec = if (type == "breast") rightMinutes * 60 else 0,
                    startTime = if (startTime > 0L) startTime else 0L,
                    endTime = if (endTime > 0L && endTime > startTime) endTime else 0L,
                    lastSwitchAt = 0L,
                    milkType = safeMilk,
                    syncId = feeding.syncId
                )
            )
        }
    }

    // ---------- 成长 ----------

    fun saveWeight(weightKg: Float, heightCm: Float?, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            weightDao.insert(
                Weight(childId = ensureChildId(), timestamp = at, weightKg = weightKg, heightCm = heightCm)
            )
        }
    }

    /** 修改一条成长记录（体重、身高、时间）。 */
    fun updateWeight(record: Weight, weightKg: Float, heightCm: Float?, at: Long) {
        viewModelScope.launch {
            weightDao.insert(
                Weight(
                    id = record.id,
                    childId = record.childId,
                    timestamp = at,
                    weightKg = weightKg,
                    heightCm = heightCm,
                    syncId = record.syncId
                )
            )
            notify("已更新成长记录")
        }
    }

    fun deleteWeight(record: Weight) {
        viewModelScope.launch {
            weightDao.delete(record)
            notify("已删除成长记录")
        }
    }

    // ---------- 睡眠（两段式） ----------

    /**
     * 开始入睡打点。若已有进行中的睡眠，直接忽略，避免重复点击产生重叠记录。
     * @return true 表示已开始计时
     */
    fun startSleep(type: String, at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val existing = _sleeps.value.firstOrNull { it.isOngoing() }
            if (existing != null) {
                notify("已有进行中的睡眠，请先点清醒")
                return@launch
            }
            sleepDao.insert(
                SleepRecord(
                    childId = ensureChildId(),
                    timestamp = at,
                    durationMinutes = 0,
                    startTime = at,
                    endTime = 0L,
                    note = type
                )
            )
            notify("已记录入睡 $type")
        }
    }

    /** 结束进行中的睡眠；跨天或时长异常时按实际差值计算。 */
    fun finishSleep(at: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val existing = _sleeps.value.firstOrNull { it.isOngoing() } ?: run {
                notify("没有进行中的睡眠")
                return@launch
            }
            val minutes = ((at - existing.startTime) / 60000L).toInt().coerceAtLeast(1)
            sleepDao.insert(
                SleepRecord(
                    id = existing.id,
                    childId = existing.childId,
                    timestamp = existing.startTime,
                    durationMinutes = minutes,
                    startTime = existing.startTime,
                    endTime = at,
                    note = existing.note
                )
            )
            notify("已记录清醒，本次 $minutes 分钟")
        }
    }

    fun updateSleep(record: SleepRecord, startAt: Long, endAt: Long, type: String) {
        viewModelScope.launch {
            val minutes = if (endAt > startAt) ((endAt - startAt) / 60000L).toInt() else 0
            sleepDao.insert(
                SleepRecord(
                    id = record.id,
                    childId = record.childId,
                    timestamp = startAt,
                    durationMinutes = minutes,
                    startTime = startAt,
                    endTime = if (endAt > startAt) endAt else 0L,
                    note = type,
                    syncId = record.syncId
                )
            )
        }
    }

    fun deleteSleep(record: SleepRecord) {
        viewModelScope.launch { sleepDao.delete(record) }
    }

    /** 保留旧入口：直接补一条已完成的睡眠。 */
    fun saveSleep(durationMinutes: Int) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            sleepDao.insert(
                SleepRecord(
                    childId = ensureChildId(),
                    timestamp = now - durationMinutes * 60000L,
                    durationMinutes = durationMinutes,
                    startTime = now - durationMinutes * 60000L,
                    endTime = now,
                    note = "小睡"
                )
            )
        }
    }

    // ---------- 便便 ----------

    fun saveDiaper(
        type: String,
        color: String?,
        amount: String? = null,
        consistency: String? = null,
        at: Long = System.currentTimeMillis(),
        photoPath: String? = null
    ) {
        viewModelScope.launch {
            diaperRecordDao.insert(
                DiaperRecord(
                    childId = ensureChildId(),
                    timestamp = at,
                    type = type,
                    stoolColor = color,
                    stoolAmount = amount,
                    stoolConsistency = consistency,
                    photoPath = photoPath
                )
            )
        }
    }

    fun updateDiaper(
        record: DiaperRecord,
        type: String,
        color: String?,
        amount: String?,
        consistency: String?,
        at: Long,
        photoPath: String? = record.photoPath
    ) {
        viewModelScope.launch {
            diaperRecordDao.insert(
                DiaperRecord(
                    id = record.id,
                    childId = record.childId,
                    timestamp = at,
                    type = type,
                    stoolColor = color,
                    stoolAmount = amount,
                    stoolConsistency = consistency,
                    photoPath = photoPath,
                    syncId = record.syncId
                )
            )
        }
    }

    fun deleteDiaper(record: DiaperRecord) {
        viewModelScope.launch { diaperRecordDao.delete(record) }
    }

    // ---------- 提示 ----------

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private fun notify(text: String) {
        _message.value = text
    }

    fun consumeMessage() {
        _message.value = null
    }
}
