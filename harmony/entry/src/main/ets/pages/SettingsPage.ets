import { router } from '@kit.ArkUI';
import { AppDb } from '../data/Db';
import { Pro, PRO_PRICE_YUAN, ProFeature } from '../pay/Pro';

/** 设置：宝宝信息 / 局域网同步 / 买断解锁 / 关于。 */
@Component
export struct SettingsPage {
  @State nickname: string = '宝宝';
  @State isPro: boolean = false;
  @State proTip: string = '';
  @State opCount: number = 0;

  aboutToAppear(): void {
    this.load();
  }

  async load(): Promise<void> {
    const list = await AppDb.get().children();
    if (list.length > 0) {
      this.nickname = list[0].nickname;
    }
    this.isPro = await Pro.isPro();
    const rows = await AppDb.get().rows('SELECT COUNT(*) AS c FROM ops');
    this.opCount = rows.length > 0 ? (rows[0]['c'] as number) : 0;
  }

  @Builder
  card(title: string, subtitle: string, action: () => void) {
    Column({ space: 4 }) {
      Text(title)
        .fontSize(16)
        .fontWeight(FontWeight.Medium)
        .fontColor('#3A2B2F')
      Text(subtitle)
        .fontSize(12)
        .fontColor('#8A7378')
    }
    .alignItems(HorizontalAlign.Start)
    .width('100%')
    .padding(16)
    .backgroundColor('#FFFFFF')
    .borderRadius(18)
    .onClick(action)
  }

  build() {
    Scroll() {
      Column({ space: 10 }) {
        Text('设置')
          .fontSize(24)
          .fontWeight(FontWeight.Bold)
          .fontColor('#E8829B')
          .width('100%')
          .margin({ bottom: 4 })

        this.card(`${this.nickname}`, '宝宝资料 · 昵称与生日', () => {
        })

        this.card('局域网快速同步', `已录制 ${this.opCount} 条变更 · 两台手机对等合并`, () => {
          router.pushUrl({ url: 'pages/SyncPage' });
        })

        Column({ space: 8 }) {
          Text(this.isPro ? '已解锁进阶版 · 感谢支持' : `进阶版 ¥${PRO_PRICE_YUAN}（一次买断）`)
            .fontSize(16)
            .fontWeight(FontWeight.Medium)
            .fontColor('#3A2B2F')
          Text('多宝宝 / 成长报告导出 / 主题包 / 音频备忘')
            .fontSize(12)
            .fontColor('#8A7378')
          if (!this.isPro) {
            Button('解锁进阶版')
              .width('100%')
              .height(44)
              .backgroundColor('#E8829B')
              .onClick(async () => {
                const ok = await Pro.purchase(getContext(this) as common.UIAbilityContext);
                this.isPro = ok;
                this.proTip = ok ? '已解锁（当前为本地模拟，需接入 IAP 后上线）' : '支付未完成';
              })
          } else {
            Text('免费版功能：记录 / 时间轴 / 日记 / 提醒 / 局域网同步 / 导出备份')
              .fontSize(12)
              .fontColor('#8A7378')
          }
          if (this.proTip.length > 0) {
            Text(this.proTip).fontSize(12).fontColor('#C9647C')
          }
        }
        .alignItems(HorizontalAlign.Start)
        .width('100%')
        .padding(16)
        .backgroundColor('#FFFFFF')
        .borderRadius(18)

        this.card('关于', '小欧欧 · 鸿蒙版 v1.0.0 · 数据只存本机与你的另一台手机', () => {
        })
      }
      .width('100%')
      .padding(16)
      .alignItems(HorizontalAlign.Start)
    }
    .width('100%')
    .height('100%')
  }
}
