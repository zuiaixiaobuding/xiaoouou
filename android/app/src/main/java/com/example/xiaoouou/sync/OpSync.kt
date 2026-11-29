package com.example.xiaoouou.sync

import android.util.Log
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.DiaryEntry
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.Op
import com.example.xiaoouou.data.entity.OpBaseline
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.SyncMeta
import com.example.xiaoouou.data.entity.Weight
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.util.UUID

/**
 * 字段级 op 同步的核心。
 *
 * 模型（对等，无主设备）：
 * 1. 每台手机本地都是完整副本，离线可写；
 * 2. 写入不直接同步，而是由 [OpReconciler] 比对"录制基线"生成本地 op；
 * 3. 对端发来 op，按 `(lamport, deviceId)` 做字段级 LWW，谁大谁赢；
 * 4. 删除是 tombstone（field=__deleted），永不物理传播删除；
 * 5. 任何一方都不发送、也不接受"整库覆盖"。
 */
object OpFields {
    const val DELETED = "__deleted"
    /** 宝宝归属：跨设备用「昵称|生日」当键，本机 id 不能跨设备用。 */
    const val CHILD = "__child"

    /** 只是给界面/重复判定看的墙钟，不参与裁决 */
    const val WALL = "__wall"
}

/** 一条记录的字段快照。值统一编码成 JSON 标量字符串（null 表示清空）。 */
data class RecordSnapshot(
    val entity: String,
    val syncId: String,
    val childKey: String,
    val deleted: Boolean,
    val fields: MutableMap<String, String?>
)

interface EntitySpec {
    val name: String
    /** 导出所有物理行（含软删除），用于录制与基线比对。 */
    suspend fun dump(db: BabyDatabase): List<RecordSnapshot>
    suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot?
    /** 按字段快照写回（不存在则插入）。 */
    suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long)
}

// ---------------- 编码工具 ----------------

fun encodeValue(v: Any?): String? = when (v) {
    null -> null
    is String -> JSONObject.quote(v)
    is Boolean -> if (v) "1" else "0"
    else -> v.toString()
}

fun decodeValue(raw: String?): Any? = when {
    raw == null -> null
    raw == "1" || raw == "0" -> raw == "1"
    else -> runCatching { JSONTokener(raw).nextValue() }.getOrNull()
}

private fun asLong(fields: Map<String, String?>, key: String, def: Long = 0L): Long =
    (decodeValue(fields[key]) as? Number)?.toLong() ?: def

private fun asInt(fields: Map<String, String?>, key: String, def: Int = 0): Int =
    (decodeValue(fields[key]) as? Number)?.toInt() ?: def

private fun asFloat(fields: Map<String, String?>, key: String, def: Float = 0f): Float =
    (decodeValue(fields[key]) as? Number)?.toFloat() ?: def

private fun asString(fields: Map<String, String?>, key: String): String? =
    decodeValue(fields[key]) as? String

private fun asBool(fields: Map<String, String?>, key: String): Boolean =
    decodeValue(fields[key]) as? Boolean ?: false

fun encodeMap(map: Map<String, String?>): String = JSONObject().apply {
    map.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) }
}.toString()

fun decodeMap(json: String): MutableMap<String, String?> = LinkedHashMap<String, String?>().apply {
    val o = JSONObject(json)
    o.keys().forEach { k -> put(k, if (o.isNull(k)) null else o.getString(k)) }
}

fun childKeyOf(nickname: String, birthDate: Long): String = "$nickname|$birthDate"

// ---------------- 各实体 ----------------

object EntitySpecs {
    val all: List<EntitySpec> = listOf(
        FeedingSpec, SleepSpec, DiaperSpec, WeightSpec, DiarySpec, ReminderSpec, HealthSpec
    )

    fun byName(name: String): EntitySpec? = all.firstOrNull { it.name == name }
}

/** 把「昵称|生日」解析成本机 childId，没有就建一个。 */
private suspend fun resolveChild(db: BabyDatabase, childKey: String): Long {
    val parts = childKey.split("|")
    val nickname = parts.getOrNull(0)?.ifBlank { "宝宝" } ?: "宝宝"
    val birth = parts.getOrNull(1)?.toLongOrNull() ?: 0L
    val all = db.childDao().observeAll().first()
    all.firstOrNull { it.nickname == nickname && it.birthDate == birth }?.let { return it.id }
    return db.childDao().insert(
        Child(
            nickname = nickname,
            birthDate = if (birth > 0) birth else System.currentTimeMillis(),
            gender = "未知"
        )
    )
}

private suspend fun childKeyOf(db: BabyDatabase, childId: Long): String {
    val c = db.childDao().observeAll().first().firstOrNull { it.id == childId }
    return if (c == null) "宝宝|0" else childKeyOf(c.nickname, c.birthDate)
}

private fun mediaNamesOf(paths: String?): String? =
    paths?.split("|")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.joinToString("|") { File(it).name }
        ?.takeIf { it.isNotBlank() }

private fun localPathsMatching(paths: String?, names: String?): String? {
    if (names.isNullOrBlank()) return null
    val wanted = names.split("|").filter { it.isNotBlank() }
    val have = paths?.split("|")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    val kept = wanted.mapNotNull { name -> have.firstOrNull { File(it).name == name } }
    return kept.takeIf { it.isNotEmpty() }?.joinToString("|")
}

object FeedingSpec : EntitySpec {
    override val name = "feeding"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.feedingDao().allForSync().map { f -> toSnapshot(db, f) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.feedingDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, f: Feeding) = RecordSnapshot(
        entity = name,
        syncId = f.syncId,
        childKey = childKeyOf(db, f.childId),
        deleted = f.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, f.childId)),
            "timestamp" to encodeValue(f.timestamp),
            "type" to encodeValue(f.type),
            "amountMl" to encodeValue(f.amountMl),
            "leftDurationSec" to encodeValue(f.leftDurationSec),
            "rightDurationSec" to encodeValue(f.rightDurationSec),
            "startTime" to encodeValue(f.startTime),
            "endTime" to encodeValue(f.endTime),
            "lastSwitchAt" to encodeValue(f.lastSwitchAt),
            "pausedAt" to encodeValue(f.pausedAt),
            "elapsedSec" to encodeValue(f.elapsedSec),
            "milkType" to encodeValue(f.milkType)
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.feedingDao().bySyncId(snapshot.syncId)
        db.feedingDao().insert(
            Feeding(
                id = existing?.id ?: 0,
                childId = childId,
                timestamp = asLong(f, "timestamp"),
                type = asString(f, "type") ?: "bottle",
                amountMl = (decodeValue(f["amountMl"]) as? Number)?.toInt(),
                leftDurationSec = (decodeValue(f["leftDurationSec"]) as? Number)?.toInt(),
                rightDurationSec = (decodeValue(f["rightDurationSec"]) as? Number)?.toInt(),
                startTime = asLong(f, "startTime"),
                endTime = asLong(f, "endTime"),
                lastSwitchAt = asLong(f, "lastSwitchAt"),
                pausedAt = asLong(f, "pausedAt"),
                elapsedSec = asInt(f, "elapsedSec"),
                syncId = snapshot.syncId,
                milkType = asString(f, "milkType"),
                deleted = snapshot.deleted
            )
        )
    }
}

object SleepSpec : EntitySpec {
    override val name = "sleep"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.sleepDao().allForSync().map { toSnapshot(db, it) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.sleepDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, s: SleepRecord) = RecordSnapshot(
        entity = name,
        syncId = s.syncId,
        childKey = childKeyOf(db, s.childId),
        deleted = s.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, s.childId)),
            "timestamp" to encodeValue(s.timestamp),
            "durationMinutes" to encodeValue(s.durationMinutes),
            "startTime" to encodeValue(s.startTime),
            "endTime" to encodeValue(s.endTime),
            "note" to encodeValue(s.note)
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.sleepDao().bySyncId(snapshot.syncId)
        db.sleepDao().insert(
            SleepRecord(
                id = existing?.id ?: 0,
                childId = childId,
                timestamp = asLong(f, "timestamp"),
                durationMinutes = asInt(f, "durationMinutes"),
                startTime = asLong(f, "startTime"),
                endTime = asLong(f, "endTime"),
                note = asString(f, "note"),
                syncId = snapshot.syncId,
                deleted = snapshot.deleted
            )
        )
    }
}

object DiaperSpec : EntitySpec {
    override val name = "diaper"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.diaperRecordDao().allForSync().map { toSnapshot(db, it) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.diaperRecordDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, d: DiaperRecord) = RecordSnapshot(
        entity = name,
        syncId = d.syncId,
        childKey = childKeyOf(db, d.childId),
        deleted = d.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, d.childId)),
            "timestamp" to encodeValue(d.timestamp),
            "type" to encodeValue(d.type),
            "stoolColor" to encodeValue(d.stoolColor),
            "stoolAmount" to encodeValue(d.stoolAmount),
            "stoolConsistency" to encodeValue(d.stoolConsistency),
            // 只传文件名，照片本体走媒体阶段
            "photoName" to encodeValue(d.photoPath?.let { File(it).name })
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.diaperRecordDao().bySyncId(snapshot.syncId)
        val photoName = asString(f, "photoName")
        val localPath = localPathsMatching(existing?.photoPath, photoName)
            ?: (if (photoName.isNullOrBlank()) null else localPathsMatching(null, photoName))
        db.diaperRecordDao().insert(
            DiaperRecord(
                id = existing?.id ?: 0,
                childId = childId,
                timestamp = asLong(f, "timestamp"),
                type = asString(f, "type") ?: "小便",
                stoolColor = asString(f, "stoolColor"),
                stoolAmount = asString(f, "stoolAmount"),
                stoolConsistency = asString(f, "stoolConsistency"),
                photoPath = localPath,
                syncId = snapshot.syncId,
                deleted = snapshot.deleted
            )
        )
    }
}

object WeightSpec : EntitySpec {
    override val name = "weight"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.weightDao().allForSync().map { toSnapshot(db, it) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.weightDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, w: Weight) = RecordSnapshot(
        entity = name,
        syncId = w.syncId,
        childKey = childKeyOf(db, w.childId),
        deleted = w.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, w.childId)),
            "timestamp" to encodeValue(w.timestamp),
            "weightKg" to encodeValue(w.weightKg),
            "heightCm" to encodeValue(w.heightCm)
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.weightDao().bySyncId(snapshot.syncId)
        db.weightDao().insert(
            Weight(
                id = existing?.id ?: 0,
                childId = childId,
                timestamp = asLong(f, "timestamp"),
                weightKg = asFloat(f, "weightKg"),
                heightCm = (decodeValue(f["heightCm"]) as? Number)?.toFloat(),
                syncId = snapshot.syncId,
                deleted = snapshot.deleted
            )
        )
    }
}

object DiarySpec : EntitySpec {
    override val name = "diary"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.diaryEntryDao().allForSync().map { toSnapshot(db, it) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.diaryEntryDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, e: DiaryEntry) = RecordSnapshot(
        entity = name,
        syncId = e.syncId,
        childKey = childKeyOf(db, e.childId),
        deleted = e.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, e.childId)),
            "timestamp" to encodeValue(e.timestamp),
            "textContent" to encodeValue(e.textContent),
            "isMilestone" to encodeValue(e.isMilestone),
            "mediaNames" to encodeValue(mediaNamesOf(e.mediaPaths))
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.diaryEntryDao().bySyncId(snapshot.syncId)
        val names = asString(f, "mediaNames")
        val paths = localPathsMatching(existing?.mediaPaths, names)
        db.diaryEntryDao().insert(
            DiaryEntry(
                id = existing?.id ?: 0,
                childId = childId,
                timestamp = asLong(f, "timestamp"),
                textContent = asString(f, "textContent"),
                mediaPaths = paths,
                isMilestone = asBool(f, "isMilestone"),
                syncId = snapshot.syncId,
                deleted = snapshot.deleted
            )
        )
    }
}

object ReminderSpec : EntitySpec {
    override val name = "reminder"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.reminderItemDao().allForSync().map { toSnapshot(db, it) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.reminderItemDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, r: ReminderItem) = RecordSnapshot(
        entity = name,
        syncId = r.syncId,
        childKey = childKeyOf(db, r.childId),
        deleted = r.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, r.childId)),
            "type" to encodeValue(r.type),
            "title" to encodeValue(r.title),
            "dueDate" to encodeValue(r.dueDate),
            "status" to encodeValue(r.status),
            "sourceNote" to encodeValue(r.sourceNote),
            "advanceMinutes" to encodeValue(r.advanceMinutes)
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.reminderItemDao().bySyncId(snapshot.syncId)
        db.reminderItemDao().insert(
            ReminderItem(
                id = existing?.id ?: 0,
                childId = childId,
                type = asString(f, "type") ?: "vaccine",
                title = asString(f, "title") ?: "提醒",
                dueDate = asLong(f, "dueDate"),
                status = asString(f, "status") ?: "pending",
                sourceNote = asString(f, "sourceNote"),
                advanceMinutes = asInt(f, "advanceMinutes"),
                syncId = snapshot.syncId,
                deleted = snapshot.deleted
            )
        )
    }
}

object HealthSpec : EntitySpec {
    override val name = "health"

    override suspend fun dump(db: BabyDatabase): List<RecordSnapshot> =
        db.healthDao().allForSync().map { toSnapshot(db, it) }

    override suspend fun load(db: BabyDatabase, syncId: String): RecordSnapshot? =
        db.healthDao().bySyncId(syncId)?.let { toSnapshot(db, it) }

    private suspend fun toSnapshot(db: BabyDatabase, h: HealthRecord) = RecordSnapshot(
        entity = name,
        syncId = h.syncId,
        childKey = childKeyOf(db, h.childId),
        deleted = h.deleted,
        fields = linkedMapOf(
            OpFields.CHILD to encodeValue(childKeyOf(db, h.childId)),
            "timestamp" to encodeValue(h.timestamp),
            "type" to encodeValue(h.type),
            "value" to encodeValue(h.value),
            "note" to encodeValue(h.note)
        )
    )

    override suspend fun upsert(db: BabyDatabase, snapshot: RecordSnapshot, childId: Long) {
        val f = snapshot.fields
        val existing = db.healthDao().bySyncId(snapshot.syncId)
        db.healthDao().insert(
            HealthRecord(
                id = existing?.id ?: 0,
                childId = childId,
                timestamp = asLong(f, "timestamp"),
                type = asString(f, "type") ?: "temp",
                value = asFloat(f, "value"),
                note = asString(f, "note"),
                syncId = snapshot.syncId,
                deleted = snapshot.deleted
            )
        )
    }
}

// ---------------- 设备时钟 ----------------

/** 同一台设备只保留一个时钟实例，避免两个 ViewModel 各算各的 Lamport。 */
object OpClocks {
    private val map = HashMap<BabyDatabase, OpClock>()

    fun of(db: BabyDatabase): OpClock = synchronized(map) {
        map.getOrPut(db) { OpClock(db) }
    }
}

/** 设备身份 + Lamport 时钟，持久化在 sync_meta（单行）。 */
class OpClock(private val db: BabyDatabase) {
    private val mutex = Mutex()
    private var cached: SyncMeta? = null

    private suspend fun load(): SyncMeta {
        val cur = cached ?: db.syncMetaDao().get()
        if (cur != null && cur.deviceId.isNotBlank()) {
            cached = cur
            return cur
        }
        val fresh = cur?.copy(deviceId = UUID.randomUUID().toString())
            ?: SyncMeta(deviceId = UUID.randomUUID().toString())
        db.syncMetaDao().put(fresh)
        cached = fresh
        Log.d(TAG, "device id = ${fresh.deviceId}")
        return fresh
    }

    suspend fun deviceId(): String = load().deviceId

    /** 预留 n 个连续 lamport，返回第一个。 */
    suspend fun reserve(n: Int): Long = mutex.withLock {
        val meta = load()
        val first = meta.lamport + 1
        val updated = meta.copy(lamport = meta.lamport + n.coerceAtLeast(1))
        db.syncMetaDao().put(updated)
        cached = updated
        first
    }

    /** 收到对端的 lamport，把本机时钟推到不小于它。 */
    suspend fun observe(lamport: Long) = mutex.withLock {
        val meta = load()
        if (lamport > meta.lamport) {
            val updated = meta.copy(lamport = lamport)
            db.syncMetaDao().put(updated)
            cached = updated
        }
    }

    suspend fun current(): Long = load().lamport

    companion object {
        private const val TAG = "OpClock"
    }
}

// ---------------- 录制（本地变更 → op） ----------------

class OpReconciler(private val db: BabyDatabase, private val clock: OpClock) {

    /**
     * 扫一遍本地表，和基线比对，把变化记成 op。
     * 启动、同步前后各跑一次即可；即使漏跑，下次比对也能补上。
     */
    suspend fun reconcile(): Int {
        val deviceId = clock.deviceId()
        var emitted = 0
        for (spec in EntitySpecs.all) {
            val baseline = HashMap<String, MutableMap<String, String?>>()
            db.baselineDao().byEntity(spec.name).forEach {
                baseline[it.recordSyncId] = decodeMap(it.json)
            }
            val rows = spec.dump(db)
            val seen = HashSet<String>()
            for (row in rows) {
                seen += row.syncId
                // 软删也当成一个字段，这样"删掉一条"能作为 tombstone op 传播出去
                val current = LinkedHashMap<String, String?>(row.fields)
                current[OpFields.DELETED] = encodeValue(row.deleted)
                val prev = baseline[row.syncId]
                val changed: List<Pair<String, String?>> = if (prev == null) {
                    current.map { it.key to it.value }
                } else {
                    diff(prev, current)
                }
                if (changed.isNotEmpty()) {
                    val first = clock.reserve(changed.size)
                    changed.forEachIndexed { i, (field, value) ->
                        db.opDao().deleteField(spec.name, row.syncId, field)
                        db.opDao().insert(
                            Op(
                                opId = UUID.randomUUID().toString(),
                                entity = spec.name,
                                recordSyncId = row.syncId,
                                field = field,
                                value = value,
                                lamport = first + i,
                                deviceId = deviceId,
                                wallTs = System.currentTimeMillis()
                            )
                        )
                    }
                    db.baselineDao().put(OpBaseline(spec.name, row.syncId, encodeMap(current)))
                    emitted += changed.size
                }
            }
            // 基线里有、表里没有 → 这条被本地删了，写 tombstone
            for ((syncId, _) in baseline) {
                if (syncId in seen) continue
                val lamport = clock.reserve(1)
                db.opDao().deleteField(spec.name, syncId, OpFields.DELETED)
                db.opDao().insert(
                    Op(
                        opId = UUID.randomUUID().toString(),
                        entity = spec.name,
                        recordSyncId = syncId,
                        field = OpFields.DELETED,
                        value = "1",
                        lamport = lamport,
                        deviceId = deviceId,
                        wallTs = System.currentTimeMillis()
                    )
                )
                db.baselineDao().put(OpBaseline(spec.name, syncId, "{}"))
                emitted++
            }
        }
        if (emitted > 0) Log.d(TAG, "emitted $emitted ops")
        return emitted
    }

    private fun diff(
        before: Map<String, String?>,
        after: Map<String, String?>
    ): List<Pair<String, String?>> {
        val out = ArrayList<Pair<String, String?>>()
        after.forEach { (k, v) -> if (before[k] != v) out += k to v }
        // 字段被清空（键消失）：按 null 处理
        before.forEach { (k, v) -> if (k !in after && v != null) out += k to null }
        return out
    }

    companion object {
        private const val TAG = "OpReconciler"
    }
}

// ---------------- 合并（对端 op → 本地） ----------------

data class OpMergeResult(val accepted: Int, val touchedRecords: Int)

class OpMerger(private val db: BabyDatabase, private val clock: OpClock) {

    /** 字段级 LWW：`(lamport, deviceId)` 大者胜。 */
    private fun wins(incoming: Op, current: Op): Boolean {
        if (incoming.lamport != current.lamport) return incoming.lamport > current.lamport
        return incoming.deviceId > current.deviceId
    }

    suspend fun apply(incoming: List<Op>): OpMergeResult {
        var accepted = 0
        val touched = LinkedHashSet<Pair<String, String>>()
        for (op in incoming) {
            clock.observe(op.lamport)
            val cur = db.opDao().find(op.entity, op.recordSyncId, op.field)
            if (cur != null && !wins(op, cur)) continue
            db.opDao().deleteField(op.entity, op.recordSyncId, op.field)
            db.opDao().insert(op)
            accepted++
            touched += op.entity to op.recordSyncId
        }
        touched.forEach { (entity, syncId) -> materialize(entity, syncId) }
        return OpMergeResult(accepted, touched.size)
    }

    /** 把某条记录的所有 op 物化回业务表。 */
    private suspend fun materialize(entity: String, syncId: String) {
        val spec = EntitySpecs.byName(entity) ?: return
        val ops = db.opDao().forRecord(entity, syncId)
        if (ops.isEmpty()) return
        val deleted = ops.any { it.field == OpFields.DELETED && it.value == "1" }
        val existing = spec.load(db, syncId)
        val fields = LinkedHashMap<String, String?>()
        existing?.fields?.forEach { (k, v) -> fields[k] = v }
        ops.filter { it.field != OpFields.DELETED }.forEach { o -> fields[o.field] = o.value }
        val childKey = fields[OpFields.CHILD]?.let { decodeValue(it) as? String } ?: "宝宝|0"
        val childId = resolveChild(db, childKey)
        spec.upsert(db, RecordSnapshot(entity, syncId, childKey, deleted, fields), childId)
        val baseline = LinkedHashMap<String, String?>(fields)
        baseline[OpFields.DELETED] = encodeValue(deleted)
        db.baselineDao().put(OpBaseline(entity, syncId, encodeMap(baseline)))
    }
}
