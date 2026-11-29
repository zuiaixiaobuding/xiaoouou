// 文件路径：app/src/main/java/com/example/xiaoouou/sync/SyncDevice.kt
package com.example.xiaoouou.sync

/**
 * 同一 WiFi 下发现的一台设备。
 *
 * @param serviceName NSD 服务名，同时用作列表去重的 key
 * @param host 解析出来的 IPv4 地址
 * @param port 服务端 ServerSocket 实际监听的端口（动态分配，不是硬编码）
 */
data class SyncDevice(
    val serviceName: String,
    val host: String,
    val port: Int
)
