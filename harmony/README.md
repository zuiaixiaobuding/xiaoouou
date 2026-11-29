# 小欧欧 · 鸿蒙版（HarmonyOS NEXT）

> 本目录是一份**可直接用 DevEco Studio 打开的鸿蒙工程**（ArkTS / ArkUI，API 12），
> 把 Android 版（v2.4.1，字段级 op 同步）迁移过来。

## 一、环境状态（必须先看）

| 项 | 状态 |
|---|---|
| 本机 DevEco Studio / HarmonyOS SDK | **未安装** |
| `ohpm` / `hdc` / `hvigorw` | 均不存在 |
| 能否自动下载 | 不能：官方 Command Line Tools / SDK 由华为开发者联盟分发，**下载需要登录华为开发者账号**（[官方获取说明](https://developer.huawei.com/consumer/en/doc/doccenter-deveco-studio/ide-commandline-get)、[社区讨论：没有公开固定链接](https://developer.huawei.com/consumer/cn/forum/topic/0204191202160911183)） |
| 结论 | 工程与代码已就绪，但**本机无法编译 `.hap`、无法签名、无法验证运行** |

所以：**这份代码没有在真机/模拟器上跑过，也没有编译过**。你需要用自己有开发者账号的机器：
装 DevEco Studio 5.0+ → 打开本目录 → 配 SDK → 编译 → 签名 → 上架。

## 二、已实现（可直接编译尝试）

```
entry/src/main/ets/
├─ model/Models.ets        实体定义（与 Android Room 实体一一对应）
├─ data/Db.ets             关系型数据库 schema（与 Android v14 一致）+ 常用查询
├─ sync/OpSync.ets         字段级 op 引擎：Lamport 时钟 / 录制基线 / LWW 合并 / 导出应用
├─ sync/LanSync.ets        局域网同步传输层（帧编解码 + 握手流程；TCP/mDNS 待实测）
├─ pay/Pro.ets             免费/买断开关 + IAP 接入位
├─ entryability/EntryAbility.ets
└─ pages/                  Index（四个 Tab）/ HomePage / TimelinePage / DiaryPage / SettingsPage / SyncPage
```

要点：

- **数据库结构**和 Android v14 完全一致（`feedings` / `sleep_records` / `diaper_records` /
  `weights` / `diary_entries` / `reminder_items` / `health_records` / `children` +
  `ops` / `op_baseline` / `sync_meta`，各表带 `deleted` 软删除、`syncId` 跨设备身份）。
- **同步模型**是"对等 + 字段级 LWW + tombstone"，与 Android 2.4.x 同一套：
  冲突比较 `(lamport, deviceId)`，大者胜；删除是 `field=__deleted` 的 op；
  媒体只同步文件名，路径各端自算。
- **op 包 JSON 格式两端一致**（`{"proto":3,"device":...,"lamport":...,"ops":[...]}`），
  将来可以让鸿蒙手机和安卓手机直接互相同步——这是这个版本最大的价值点。

## 三、还没做（上架前必须补）

1. **TCP / mDNS 实测**：`LanSync.ets` 里 `startServer` 的端口获取、`mdns` 广播与发现需要按 API 12 实际接口改；
2. **媒体**：照片/视频选择（`photoAccessHelper`）、落盘、文件名映射回填；
3. **提醒/通知**：后台代理（`backgroundTaskManager`）+ 通知，替代 Android 的 WorkManager；
4. **多宝宝**、**成长报告导出（PDF）**、**主题包**、**音频备忘**（买断项）；
5. **IAP 正式接入**：AppGallery Connect 建商品 + `@kit.IAPKit` 下单/校验（现在只是本地开关）；
6. **桌面卡片**（鸿蒙的差异化，建议做"喂奶计时"卡片，免费）；
7. 深色模式、字体缩放、无障碍标签等细节。

## 四、编译与上架步骤

```bash
# 1. 安装 DevEco Studio 5.0+（含 SDK API 12 / 鸿蒙 5.0）
# 2. 打开本目录（File → Open → 选择 harmony-xiaoouou）
# 3. 首次同步：DevEco 会自动执行 ohpm install / hvigor 同步
# 4. 签名：File → Project Structure → Signing Configs → 勾选 Automatically generate signature
#    （需登录华为开发者账号）
# 5. 编译：Build → Build Hap(s)/APP(s) → Build Hap(s)
#    产物：entry/build/default/outputs/default/entry-default-signed.hap
# 6. 真机安装：hdc install entry-default-signed.hap
# 7. 上架：AppGallery Connect → 我的应用 → 上架 → 上传 .hap + 截图 + 隐私政策
```

## 五、给评审看的卖点（也写进商店页）

- **数据只在本机**：不上传服务器，两台手机同一 WiFi 直连合并；
- **对等同步**：没有"主设备"，谁都能改、删除也会同步过去；
- **字段级合并**：两边同时改同一条记录不会互相覆盖；
- **一次买断**：没有订阅、没有广告。

## 六、免责

本工程为迁移初版，未编译验证。文档中"已实现"指代码已写好，不等于已通过鸿蒙编译器。
建议先跑通"首页 + 时间轴 + 日记 + 同步"，再补买断项，最后上架。
