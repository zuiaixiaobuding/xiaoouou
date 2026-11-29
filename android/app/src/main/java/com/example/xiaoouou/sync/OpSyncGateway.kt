package com.example.xiaoouou.sync

import android.util.Log
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.Op
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 把 [OpMerger] / [OpReconciler] 包装成同步层用的接口。
 *
 * 线上传输的就是 op 列表：任何一方都不发整库，也不接受整库覆盖。
 */
class OpSyncGateway(
    private val db: BabyDatabase,
    private val clock: OpClock,
    private val reconciler: OpReconciler,
    private val merger: OpMerger
) {

    /** 内容勾选 → 允许同步的 entity 集合。 */
    private fun entitiesOf(selection: Set<String>): Set<String> = buildSet {
        if (SyncContent.FEEDING in selection) add("feeding")
        if (SyncContent.SLEEP in selection) add("sleep")
        if (SyncContent.DIAPER in selection) add("diaper")
        if (SyncContent.WEIGHT in selection) add("weight")
        if (SyncContent.DIARY in selection) add("diary")
        if (SyncContent.REMINDER in selection) add("reminder")
        if (SyncContent.HEALTH in selection) add("health")
    }

    /** 先把本地变化录成 op，再导出。 */
    suspend fun reconcile() = reconciler.reconcile()

    /** 导出 op 增量：`{"device":..., "lamport":..., "ops":[...]}`。 */
    suspend fun exportOps(selection: Set<String>): String {
        val allow = entitiesOf(selection)
        val ops = db.opDao().all().filter { it.entity in allow }
        val arr = JSONArray()
        ops.forEach { op ->
            arr.put(
                JSONObject().apply {
                    put("opId", op.opId)
                    put("entity", op.entity)
                    put("recordSyncId", op.recordSyncId)
                    put("field", op.field)
                    put("value", op.value ?: JSONObject.NULL)
                    put("lamport", op.lamport)
                    put("deviceId", op.deviceId)
                    put("wallTs", op.wallTs)
                }
            )
        }
        return JSONObject().apply {
            put("proto", SocketSyncProtocol.PROTO)
            put("device", clock.deviceId())
            put("lamport", clock.current())
            put("ops", arr)
        }.toString()
    }

    /** 接收对方的 op 列表，按字段级 LWW 合并，返回真正被采纳的 op 数。 */
    suspend fun applyOps(json: String): Int {
        val root = JSONObject(json)
        val arr = root.optJSONArray("ops") ?: return 0
        val incoming = ArrayList<Op>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val entity = o.optString("entity")
            val syncId = o.optString("recordSyncId")
            val field = o.optString("field")
            if (entity.isBlank() || syncId.isBlank() || field.isBlank()) continue
            incoming += Op(
                opId = o.optString("opId").ifBlank { java.util.UUID.randomUUID().toString() },
                entity = entity,
                recordSyncId = syncId,
                field = field,
                value = if (o.isNull("value")) null else o.optString("value"),
                lamport = o.optLong("lamport", 0L),
                deviceId = o.optString("deviceId", "unknown"),
                wallTs = o.optLong("wallTs", 0L)
            )
        }
        if (incoming.isEmpty()) return 0
        val result = merger.apply(incoming)
        Log.d(TAG, "applied ${result.accepted} ops, touched ${result.touchedRecords} records")
        return result.accepted
    }

    /**
     * 媒体文件落盘后，把本机路径补进日记/便便记录。
     *
     * 记录里只同步文件名（mediaNames / photoName），真正的路径各端自己算，
     * 所以对方的绝对路径永远不会覆盖本机。
     */
    suspend fun applyIncomingMedia() {
        val ops = db.opDao().all()
        val diaryNames = ops.filter { it.entity == "diary" && it.field == "mediaNames" }
        diaryNames.groupBy { it.recordSyncId }.forEach { (syncId, list) ->
            val names = list.firstOrNull()?.value?.let { decodeValue(it) as? String } ?: return@forEach
            val wanted = names.split("|").filter { it.isNotBlank() }
            if (wanted.isEmpty()) return@forEach
            val entry = db.diaryEntryDao().bySyncId(syncId) ?: return@forEach
            val have = entry.mediaPaths?.split("|")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
            val paths = wanted.mapNotNull { name ->
                have.firstOrNull { File(it).name == name } ?: findLocalMedia(name)
            }
            if (paths.isNotEmpty()) {
                db.diaryEntryDao().updateMediaPaths(syncId, paths.joinToString("|"))
            }
        }

        val diaperNames = ops.filter { it.entity == "diaper" && it.field == "photoName" }
        diaperNames.groupBy { it.recordSyncId }.forEach { (syncId, list) ->
            val name = list.firstOrNull()?.value?.let { decodeValue(it) as? String } ?: return@forEach
            if (name.isBlank()) return@forEach
            val record = db.diaperRecordDao().bySyncId(syncId) ?: return@forEach
            val existing = record.photoPath?.takeIf { File(it).exists() && File(it).name == name }
            val path = existing ?: findLocalMedia(name)
            if (path != null) db.diaperRecordDao().updatePhotoPath(syncId, path)
        }
    }

    /** 刚收到的媒体文件落在 Pictures/Movies 下，按文件名找回来。 */
    private fun findLocalMedia(name: String): String? {
        val dirs = listOf(
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES),
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DCIM)
        )
        dirs.forEach { dir ->
            val f = File(dir, name)
            if (f.exists()) return f.absolutePath
            dir.listFiles()?.firstOrNull { it.name == name }?.let { return it.absolutePath }
        }
        return null
    }

    companion object {
        private const val TAG = "OpSyncGateway"
    }
}
