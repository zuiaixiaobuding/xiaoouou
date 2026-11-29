package com.example.xiaoouou.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import com.example.xiaoouou.ui.theme.PeachPink

/**
 * 时间轴里「点一条记录直接改」的弹窗。
 *
 * 和记录页的编辑弹窗用同一套字段与选项（选项常量放在 RecordScreen.kt 里，
 * 这里复用），避免两处各写一套导致口径不一致。
 */

@Composable
internal fun SleepRecordEditDialog(
    record: SleepRecord,
    onDismiss: () -> Unit,
    onSave: (start: Long, end: Long, type: String) -> Unit
) {
    var start by remember(record.id) {
        mutableLongStateOf(if (record.startTime > 0) record.startTime else record.timestamp)
    }
    var end by remember(record.id) {
        mutableLongStateOf(if (record.endTime > 0) record.endTime else record.timestamp)
    }
    var type by remember(record.id) { mutableStateOf(record.note ?: SLEEP_TYPES.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改睡眠记录") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SLEEP_TYPES.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                TimePickerRow(value = start, onPick = { start = it }, label = "入睡时间")
                Spacer(Modifier.height(8.dp))
                TimePickerRow(value = end, onPick = { end = it }, label = "清醒时间")
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(start, end, type) },
                colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
internal fun DiaperRecordEditDialog(
    record: DiaperRecord,
    onDismiss: () -> Unit,
    onSave: (type: String, color: String?, consistency: String?, at: Long) -> Unit
) {
    var type by remember(record.id) { mutableStateOf(record.type) }
    var consistency by remember(record.id) {
        mutableStateOf(record.stoolConsistency ?: DIAPER_CONSISTENCY[1])
    }
    var color by remember(record.id) {
        mutableStateOf(record.stoolColor ?: DIAPER_COLOR.first())
    }
    var at by remember(record.id) { mutableLongStateOf(record.timestamp) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改便便记录") },
        text = {
            Column {
                // 选项一多就换行（「红色」这种长一点的标签在窄屏会挤出屏幕）
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIAPER_TYPES.forEach { x ->
                        FilterChip(
                            selected = type == x,
                            onClick = { type = x },
                            label = { Text(x, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIAPER_CONSISTENCY.forEach { x ->
                        FilterChip(
                            selected = consistency == x,
                            onClick = { consistency = x },
                            label = { Text(x, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIAPER_COLOR.forEach { x ->
                        FilterChip(
                            selected = color == x,
                            onClick = { color = x },
                            label = { Text(x, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                TimePickerRow(value = at, onPick = { at = it })
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(type, color, consistency, at) },
                colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
internal fun GrowthRecordEditDialog(
    record: Weight,
    onDismiss: () -> Unit,
    onSave: (weightKg: Float, heightCm: Float?, at: Long) -> Unit
) {
    var weightText by remember(record.id) {
        mutableStateOf(if (record.weightKg > 0f) record.weightKg.toString() else "")
    }
    var heightText by remember(record.id) {
        mutableStateOf(record.heightCm?.takeIf { it > 0f }?.toString() ?: "")
    }
    var at by remember(record.id) { mutableLongStateOf(record.timestamp) }
    var error by remember(record.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改成长记录") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("体重 (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text("身高 (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                TimePickerRow(value = at, onPick = { at = it })
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kg = weightText.trim().toFloatOrNull()
                    if (kg == null || kg <= 0f) {
                        error = "体重需要填一个大于 0 的数字"
                    } else {
                        onSave(kg, heightText.trim().toFloatOrNull(), at)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
