# 混淆已关闭（isMinifyEnabled = false），以下规则仅作保险，不参与构建。
-keep class com.example.xiaoouou.** { *; }
-keep class androidx.room.** { *; }
-keep class androidx.compose.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class androidx.work.** { *; }
-keep class io.coil-kt.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-dontwarn androidx.room.paging.**
