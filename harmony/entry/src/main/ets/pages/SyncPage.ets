import { router } from '@kit.ArkUI';
import { AppDb } from '../data/Db';
import { OpGateway } from '../sync/OpSync';
import { LanSync, SyncDevice, SyncProgressInfo } from '../sync/LanSync';

/**
 * 局域网同步页（鸿蒙版）。
 *
 * ⚠️ 传输层（TCP/mDNS）需要在 DevEco Studio 里按 API 12 实测；
 * op 包格式与 Android 端一致，逻辑部分可直接互通。
 */
@Entry
@Component
struct SyncPage {
  @State status: string = '准备中…';
  @State percent: number = 0;
  @State devices: SyncDevice[] = [];
  @State opCount: number = 0;
  private lan: LanSync = new LanSync();
  private gateway: OpGateway = new OpGateway(AppDb.get());

  aboutToAppear(): void {
    this.boot();
  }

  aboutToDisappear(): void {
    this.lan.stopServer();
  }

  async boot(): Promise<void> {
    this.status = '录制本机变更…';
    const emitted = await this.gateway.reconcile();
    const rows = await AppDb.get().rows('SELECT COUNT(*) AS c FROM ops');
    this.opCount = rows.length > 0 ? (rows[0]['c'] as number) : 0;
    this.status = emitted > 0 ? `已录制 ${emitted} 条变更，等待另一台手机…` : '等待另一台手机…';
    await this.lan.startServer();
  }

  async syncTo(device: SyncDevice): Promise<void> {
    this.status = '正在同步…';
    try {
      const json = await this.gateway.exportOps([]);
      await this.lan.syncWith(device, json, (p: SyncProgressInfo) => {
        this.percent = p.percent;
        this.status = p.label;
      });
      this.status = '同步完成（接收端合并由服务端处理）';
    } catch (e) {
      this.status = `同步失败：${e}`;
    }
  }

  build() {
    Column({ space: 12 }) {
      Row() {
        Text('← 局域网快速同步')
          .fontSize(18)
          .fontColor('#E8829B')
          .onClick(() => {
            router.back();
          })
        Blank()
      }
      .width('100%')
      .padding({ top: 12 })

      Column({ space: 8 }) {
        Text(this.status).fontSize(16).fontColor('#3A2B2F')
        Progress({ value: this.percent, total: 100, type: ProgressType.Linear })
          .width('100%')
        Text(`本机已录制 ${this.opCount} 条字段级变更`)
          .fontSize(12)
          .fontColor('#8A7378')
      }
      .alignItems(HorizontalAlign.Start)
      .width('100%')
      .padding(16)
      .backgroundColor('#FFFFFF')
      .borderRadius(18)

      Text('两台手机都打开本页、连同一个 WiFi 即可合并。\n合并按字段进行：同一字段两边都改过时，版本号大的赢；删除也会同步过去。')
        .fontSize(12)
        .fontColor('#8A7378')
        .width('100%')

      List({ space: 8 }) {
        ForEach(this.devices, (d: SyncDevice) => {
          ListItem() {
            Row() {
              Text(d.name).fontSize(16).fontColor('#3A2B2F')
              Blank()
              Button('同步').height(36).backgroundColor('#E8829B').onClick(() => {
                this.syncTo(d);
              })
            }
            .width('100%')
            .padding(14)
            .backgroundColor('#FFFFFF')
            .borderRadius(16)
          }
        }, (d: SyncDevice) => `${d.host}:${d.port}`)
      }
      .layoutWeight(1)
    }
    .width('100%')
    .height('100%')
    .padding(16)
    .backgroundColor('#FFF7F2')
  }
}
