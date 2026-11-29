import { AppDb } from '../data/Db';
import { HomePage } from './HomePage';
import { TimelinePage } from './TimelinePage';
import { DiaryPage } from './DiaryPage';
import { SettingsPage } from './SettingsPage';

@Entry
@Component
struct Index {
  @State currentIndex: number = 0;
  @State childName: string = '宝宝';
  @State childDays: number = 0;

  aboutToAppear(): void {
    this.loadChild();
  }

  async loadChild(): Promise<void> {
    const list = await AppDb.get().children();
    if (list.length > 0) {
      this.childName = list[0].nickname;
      const days = Math.floor((Date.now() - list[0].birthDate) / 86400000);
      this.childDays = days >= 0 ? days : 0;
    }
    // 启动时补种一次 op（老数据也能参与字段级同步）
    try {
      const { OpGateway } = await import('../sync/OpSync');
      await new OpGateway(AppDb.get()).reconcile();
    } catch (e) {
      console.error(`[小欧欧] reconcile failed: ${e}`);
    }
  }

  @Builder
  tabBarBuilder(title: string, index: number) {
    Column() {
      Text(title)
        .fontSize(13)
        .fontColor(this.currentIndex === index ? '#E8829B' : '#8A7378')
        .fontWeight(this.currentIndex === index ? FontWeight.Bold : FontWeight.Normal)
    }
    .width('100%')
    .height(52)
    .justifyContent(FlexAlign.Center)
  }

  build() {
    Column() {
      Row() {
        Circle({ width: 56, height: 56 })
          .fill('#FFE3EA')
        Column() {
          Text(this.childName)
            .fontSize(22)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
          Text(this.childDays > 0 ? `· ${this.childDays}天` : '· 今天')
            .fontSize(14)
            .fontColor('#FFF2F5')
        }
        .alignItems(HorizontalAlign.Start)
        .margin({ left: 12 })
        Blank()
      }
      .width('100%')
      .padding({ left: 20, right: 20, top: 28, bottom: 18 })
      .linearGradient({
        direction: GradientDirection.Bottom,
        colors: [['#F6A9BE', 0.0], ['#FCE3E8', 1.0]]
      })

      Tabs({ barPosition: BarPosition.End, index: this.currentIndex }) {
        TabContent() {
          HomePage()
        }.tabBar(this.tabBarBuilder('首页', 0))

        TabContent() {
          TimelinePage()
        }.tabBar(this.tabBarBuilder('时间轴', 1))

        TabContent() {
          DiaryPage()
        }.tabBar(this.tabBarBuilder('日记', 2))

        TabContent() {
          SettingsPage()
        }.tabBar(this.tabBarBuilder('设置', 3))
      }
      .onChange((index: number) => {
        this.currentIndex = index;
      })
      .layoutWeight(1)
      .barHeight(52)
      .barMode(BarMode.Fixed)
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#FFF7F2')
  }
}
