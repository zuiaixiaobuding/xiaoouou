import { AppDb } from '../data/Db';

interface TimelineRow {
  kind: string;
  title: string;
  at: string;
}

/** 时间轴：按天分组列出喂奶 / 睡眠 / 便便（只读列表，编辑留待后续版本）。 */
@Component
export struct TimelinePage {
  @State rows: TimelineRow[] = [];
  @State count: number = 0;

  aboutToAppear(): void {
    this.load();
  }

  async load(): Promise<void> {
    const db = AppDb.get();
    const childId = await db.currentChildId();
    const raw = await db.timeline(childId);
    const out: TimelineRow[] = [];
    for (const r of raw) {
      const ts = r['timestamp'] as number;
      const d = new Date(ts);
      const hh = `${d.getHours()}`.padStart(2, '0');
      const mm = `${d.getMinutes()}`.padStart(2, '0');
      const day = `${d.getMonth() + 1}月${d.getDate()}日`;
      out.push({ kind: r['kind'] as string, title: r['title'] as string, at: `${day} ${hh}:${mm}` });
    }
    this.rows = out;
    this.count = out.length;
  }

  iconOf(kind: string): string {
    if (kind === 'feeding') {
      return '🍼';
    }
    if (kind === 'sleep') {
      return '🌙';
    }
    return '💧';
  }

  build() {
    Column() {
      Row() {
        Text('时间轴')
          .fontSize(24)
          .fontWeight(FontWeight.Bold)
          .fontColor('#E8829B')
        Blank()
        Text(`共 ${this.count} 条`)
          .fontSize(13)
          .fontColor('#8A7378')
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 8 })

      List({ space: 8 }) {
        ForEach(this.rows, (item: TimelineRow) => {
          ListItem() {
            Row({ space: 12 }) {
              Text(this.iconOf(item.kind)).fontSize(20)
              Column({ space: 2 }) {
                Text(item.title)
                  .fontSize(16)
                  .fontColor('#3A2B2F')
                Text(item.at)
                  .fontSize(12)
                  .fontColor('#8A7378')
              }
              .alignItems(HorizontalAlign.Start)
              Blank()
            }
            .width('100%')
            .padding(14)
            .backgroundColor('#FFFFFF')
            .borderRadius(16)
          }
        }, (item: TimelineRow) => `${item.at}-${item.title}`)
      }
      .layoutWeight(1)
      .padding({ left: 16, right: 16 })
    }
    .width('100%')
    .height('100%')
  }
}
