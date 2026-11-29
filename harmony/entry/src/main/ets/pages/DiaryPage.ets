import { AppDb } from '../data/Db';
import { DiaryEntry, newSyncId } from '../model/Models';

/** 成长日记：文字记录（图片/视频在后续版本接入 photoAccessHelper）。 */
@Component
export struct DiaryPage {
  @State entries: DiaryEntry[] = [];
  @State draft: string = '';

  aboutToAppear(): void {
    this.load();
  }

  async load(): Promise<void> {
    const db = AppDb.get();
    const childId = await db.currentChildId();
    this.entries = await db.diaryList(childId);
  }

  async save(): Promise<void> {
    const text = this.draft.trim();
    if (text.length === 0) {
      return;
    }
    const db = AppDb.get();
    const childId = await db.currentChildId();
    await db.exec(
      `INSERT INTO diary_entries (childId, timestamp, textContent, mediaPaths, isMilestone, syncId, deleted)
       VALUES (?, ?, ?, NULL, 0, ?, 0)`,
      [childId, Date.now(), text, newSyncId()]);
    this.draft = '';
    await this.load();
  }

  async remove(entry: DiaryEntry): Promise<void> {
    const db = AppDb.get();
    // 软删除：界面立刻消失，op 会把 tombstone 传给另一台手机
    await db.exec('UPDATE diary_entries SET deleted = 1 WHERE syncId = ?', [entry.syncId]);
    await this.load();
  }

  fmt(ts: number): string {
    const d = new Date(ts);
    const hh = `${d.getHours()}`.padStart(2, '0');
    const mm = `${d.getMinutes()}`.padStart(2, '0');
    return `${d.getMonth() + 1}月${d.getDate()}日 ${hh}:${mm}`;
  }

  build() {
    Column() {
      Row() {
        Text('成长日记')
          .fontSize(24)
          .fontWeight(FontWeight.Bold)
          .fontColor('#E8829B')
        Blank()
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 8 })

      Row({ space: 8 }) {
        TextInput({ placeholder: '记点什么…', text: this.draft })
          .layoutWeight(1)
          .height(44)
          .borderRadius(14)
          .onChange((v: string) => {
            this.draft = v;
          })
        Button('保存')
          .height(44)
          .backgroundColor('#E8829B')
          .onClick(() => {
            this.save();
          })
      }
      .padding({ left: 16, right: 16, bottom: 8 })

      List({ space: 10 }) {
        ForEach(this.entries, (e: DiaryEntry) => {
          ListItem() {
            Column({ space: 6 }) {
              Text(this.fmt(e.timestamp))
                .fontSize(12)
                .fontColor('#8A7378')
              Text(e.textContent === null ? '' : e.textContent)
                .fontSize(16)
                .fontColor('#3A2B2F')
              Row() {
                Blank()
                Text('删除')
                  .fontSize(13)
                  .fontColor('#C9647C')
                  .onClick(() => {
                    this.remove(e);
                  })
              }
              .width('100%')
            }
            .alignItems(HorizontalAlign.Start)
            .width('100%')
            .padding(14)
            .backgroundColor('#FFFFFF')
            .borderRadius(16)
          }
        }, (e: DiaryEntry) => e.syncId)
      }
      .layoutWeight(1)
      .padding({ left: 16, right: 16 })
    }
    .width('100%')
    .height('100%')
  }
}
