package com.example.xiaoouou.util

import android.content.Context
import com.example.xiaoouou.ui.picker.WheelPicker
import java.util.Calendar

/**
 * 统一的「日期 + 时间」选择器。
 *
 * 样式统一走 [WheelPicker]（华为风格滚轮），不再弹系统表盘：
 * 记录类的时间绝大多数是「刚才」，滚轮比表盘更容易点准。
 */
object DateTimePickerHelper {

    /**
     * 只选「几点几分」，日期保持不变。
     */
    fun pickTime(context: Context, initial: Long, onPicked: (Long) -> Unit) {
        WheelPicker.showTime(context, initial, onPicked)
    }

    /** 只改日期，保留原来的几点几分。 */
    fun pickDateKeepingTime(context: Context, initial: Long, onPicked: (Long) -> Unit) {
        WheelPicker.showDate(context, initial, onPicked)
    }

    /** 先选日期，再选时间。 */
    fun pick(context: Context, initial: Long, onPicked: (Long) -> Unit) {
        pickDateKeepingTime(context, initial) { dated ->
            // 等日期弹窗真正收起再弹时间窗，避免两个 Dialog 的 window 打架
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                pickTime(context, dated, onPicked)
            }, 150L)
        }
    }

    /**
     * 只选日期（用于宝宝生日）。
     * 回调为当天中午 12:00，避免时区/夏令时把日期算偏一天。
     */
    fun pickDate(context: Context, initial: Long, onPicked: (Long) -> Unit) {
        WheelPicker.showDate(context, initial) { picked ->
            val day = Calendar.getInstance().apply {
                timeInMillis = picked
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            onPicked(day.timeInMillis)
        }
    }
}
