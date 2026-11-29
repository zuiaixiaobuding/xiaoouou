package com.example.xiaoouou.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.xiaoouou.data.dao.AudioNoteDao
import com.example.xiaoouou.data.dao.ChildDao
import com.example.xiaoouou.data.dao.DiaperRecordDao
import com.example.xiaoouou.data.dao.DiaryEntryDao
import com.example.xiaoouou.data.dao.FeedingDao
import com.example.xiaoouou.data.dao.ReminderItemDao
import com.example.xiaoouou.data.dao.HealthDao
import com.example.xiaoouou.data.dao.SleepDao
import com.example.xiaoouou.data.dao.WeightDao
import com.example.xiaoouou.data.entity.AudioNote
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.DiaryEntry
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight

@Database(
    entities = [
        Child::class,
        Feeding::class,
        DiaperRecord::class,
        Weight::class,
        DiaryEntry::class,
        ReminderItem::class,
        SleepRecord::class,
        HealthRecord::class,
        AudioNote::class,
        com.example.xiaoouou.data.entity.Op::class,
        com.example.xiaoouou.data.entity.OpBaseline::class,
        com.example.xiaoouou.data.entity.SyncMeta::class
    ],
    version = 14,
    exportSchema = false
)
abstract class BabyDatabase : RoomDatabase() {
    abstract fun childDao(): ChildDao
    abstract fun feedingDao(): FeedingDao
    abstract fun diaperRecordDao(): DiaperRecordDao
    abstract fun weightDao(): WeightDao
    abstract fun diaryEntryDao(): DiaryEntryDao
    abstract fun reminderItemDao(): ReminderItemDao
    abstract fun sleepDao(): SleepDao
    abstract fun healthDao(): HealthDao
    abstract fun audioNoteDao(): AudioNoteDao
    abstract fun opDao(): com.example.xiaoouou.data.dao.OpDao
    abstract fun baselineDao(): com.example.xiaoouou.data.dao.BaselineDao
    abstract fun syncMetaDao(): com.example.xiaoouou.data.dao.SyncMetaDao

    companion object {
        private const val DB_NAME = "baby.db"
        private var instance: BabyDatabase? = null

        /**
         * v4 → v5：睡眠表增加 startTime / endTime / note，支持「入睡打点→清醒打点」。
         * 旧数据把 timestamp 视为入睡时刻，endTime 用 timestamp+duration 回填，
         * 保证升级后历史睡眠记录不丢、统计口径不变。
         */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sleep_records ADD COLUMN startTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sleep_records ADD COLUMN endTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sleep_records ADD COLUMN note TEXT")
                db.execSQL(
                    "UPDATE sleep_records SET startTime = timestamp WHERE startTime = 0"
                )
                db.execSQL(
                    "UPDATE sleep_records SET endTime = timestamp + durationMinutes * 60000 WHERE endTime = 0"
                )
            }
        }

        /**
         * v5 → v6：喂奶表增加 startTime / endTime，支持「开始喂奶→结束喂奶」计时。
         * 旧数据视为已完成的瞬时记录：startTime = timestamp，endTime = 0。
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE feedings ADD COLUMN startTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE feedings ADD COLUMN endTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE feedings SET startTime = timestamp WHERE startTime = 0")
            }
        }

        /**
         * v6 → v7：喂奶表增加 lastSwitchAt，支持亲喂左右侧分段计时。
         * 旧数据按「当前段从开始时刻算起」处理，不影响已完成的时长字段。
         */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE feedings ADD COLUMN lastSwitchAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE feedings SET lastSwitchAt = startTime WHERE lastSwitchAt = 0")
            }
        }

        /**
         * v7 → v8：提醒表增加 advanceMinutes，支持「提前多久提醒」。
         * 旧数据默认 0（到点提醒），保持原有行为。
         */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminder_items ADD COLUMN advanceMinutes INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * v8 → v9：宝宝表增加 avatarPath，支持宝宝专属头像。
         */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children ADD COLUMN avatarPath TEXT")
            }
        }

        /**
         * v9 → v10：尿布表增加 photoPath，支持给大便记录拍照存档。
         */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE diaper_records ADD COLUMN photoPath TEXT")
            }
        }

        /**
         * v10 → v11：喂奶表增加 milkType，区分「瓶喂母乳」和「奶粉」。
         * 旧数据留空，读取时按母乳处理。
         */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE feedings ADD COLUMN milkType TEXT")
            }
        }

        /**
         * v11 → v12：喂奶表增加暂停支持（pausedAt / elapsedSec）。
         * 旧数据两者都是 0，等价于「没暂停、累计从上次开始算」。
         */
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE feedings ADD COLUMN pausedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE feedings ADD COLUMN elapsedSec INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v12 → v13：喂奶表增加跨设备同步标识 syncId，并给存量行补上唯一值。
         *
         * 用 SQLite 的 randomblob(16) 生成 128 位随机串，等价于 UUID，
         * 避免逐行在 Kotlin 里回填（迁移里不能直接用 Kotlin 的 UUID）。
         */
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 所有需要跨设备同步的表都补上 syncId
                val tables = listOf(
                    "feedings", "sleep_records", "diaper_records",
                    "weights", "diary_entries", "reminder_items", "health_records"
                )
                tables.forEach { table ->
                    db.execSQL(
                        "ALTER TABLE $table ADD COLUMN syncId TEXT NOT NULL DEFAULT ''"
                    )
                    db.execSQL(
                        "UPDATE $table SET syncId = lower(hex(randomblob(16))) WHERE syncId = ''"
                    )
                }
            }
        }

        /**
         * v13 → v14：把"整条记录同步"升级成"字段级 op 同步"。
         *
         * - 各表加 `deleted`（软删除 tombstone 的落地面）；
         * - 新增 `ops`（字段级操作日志）、`op_baseline`（本机录制基线）、
         *   `sync_meta`（deviceId + Lamport 时钟）；
         * - 老数据不在这里补 op：首次启动时由 OpReconciler 以 lamport=0
         *   把现有记录整体"补种"成 op，保证升级后老记录也能参与同步。
         */
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tables = listOf(
                    "feedings", "sleep_records", "diaper_records",
                    "weights", "diary_entries", "reminder_items", "health_records"
                )
                tables.forEach { table ->
                    db.execSQL(
                        "ALTER TABLE $table ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0"
                    )
                }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ops` (
                        `opId` TEXT NOT NULL,
                        `entity` TEXT NOT NULL,
                        `recordSyncId` TEXT NOT NULL,
                        `field` TEXT NOT NULL,
                        `value` TEXT,
                        `lamport` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `wallTs` INTEGER NOT NULL,
                        PRIMARY KEY(`opId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ops_entity_recordSyncId` " +
                        "ON `ops` (`entity`, `recordSyncId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ops_lamport` ON `ops` (`lamport`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `op_baseline` (
                        `entity` TEXT NOT NULL,
                        `recordSyncId` TEXT NOT NULL,
                        `json` TEXT NOT NULL,
                        PRIMARY KEY(`entity`, `recordSyncId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_meta` (
                        `id` INTEGER NOT NULL,
                        `lamport` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT OR IGNORE INTO `sync_meta` (`id`, `lamport`, `deviceId`) VALUES (1, 0, '')")
            }
        }

        fun getInstance(context: Context): BabyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BabyDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(
                        MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
                        MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12,
                        MIGRATION_12_13, MIGRATION_13_14
                    )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
