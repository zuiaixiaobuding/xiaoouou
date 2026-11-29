package com.example.xiaoouou.ui.util

import java.text.SimpleDateFormat
import java.util.Locale

private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

fun formatTime(epochMillis: Long): String = formatter.format(epochMillis)
