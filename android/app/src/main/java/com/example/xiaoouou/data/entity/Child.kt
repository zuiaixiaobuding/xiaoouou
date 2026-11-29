package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "children")
class Child(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val nickname: String,
    val birthDate: Long,
    val gender: String,
    /** 宝宝专属头像（复制到应用私有目录后的路径）；空表示用默认头像 */
    val avatarPath: String? = null
)
