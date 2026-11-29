package com.example.xiaoouou.data

import com.example.xiaoouou.data.dao.ChildDao
import com.example.xiaoouou.data.entity.Child
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 「当前宝宝」的引导逻辑。
 *
 * 新装应用时 children 表为空、而 currentChildId 默认回退为 1L，会导致所有打点
 * 写到不存在的宝宝身上、首页永远显示空态。因此需要保证至少存在一个宝宝。
 *
 * 注意：HomeViewModel 与 RecordViewModel 都会在启动时调用本逻辑。若不加锁，
 * 两个协程会同时判定「表为空」并各插一条，产生重复宝宝（实测出现过相差 3ms 的两条）。
 */
object ChildBootstrap {

    private val mutex = Mutex()

    /**
     * 返回当前可用的宝宝 id；不存在则创建默认宝宝。
     * 整个过程串行执行，保证并发调用只创建一次。
     */
    suspend fun ensure(childDao: ChildDao, settingsRepository: SettingsRepository): Long =
        mutex.withLock {
            val preferred = settingsRepository.currentChildIdFlow.first()
            if (childDao.observeById(preferred).first() != null) return@withLock preferred

            // 已存在任意宝宝：把当前选中指向它
            childDao.getFirst()?.let { existing ->
                settingsRepository.saveCurrentChildId(existing.id)
                return@withLock existing.id
            }

            // 真正为空：先建一个「空档案」占位，昵称为空。
            // 不预设「小欧欧」这种名字，由新手爸妈在引导页自己填。
            val created = childDao.insert(
                Child(
                    nickname = "",
                    birthDate = System.currentTimeMillis(),
                    gender = "未知"
                )
            )
            if (created > 0) settingsRepository.saveCurrentChildId(created)
            created
        }
}
