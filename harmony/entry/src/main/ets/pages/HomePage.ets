import { AppDb } from '../data/Db';
import { newSyncId } from '../model/Models';

/**
 * 首页：距上次喂奶 / 今日汇总 / 喂奶计时 / 快捷记录。
 * 业务口径与 Android 版一致：挤奶是产出，不计入喂奶次数与间隔。
 */
@Component
export struct HomePage {
  @State sinceText: string = '还没有记录';
  @State summary: string = '';
  @State ongoingStart: number = 0;
  @State elapsedText: string = '';
  private timerId: number = -1;

  aboutToAppear(): void {
    this.refresh();
    this.timerId = setInterval(() => {
      this.refresh();
    }, 1000);
  }

  aboutToDisappear(): void {
    if (this.timerId >= 0) {
      clearInterval(this.timerId);
      this.timerId = -1;
    }
  }

  async refresh(): Promise<void> {
    const db = AppDb.get();
    const childId = await db.currentChildId();
    this.summary = await db.todaySummary(childId);

    const since = await db.sinceLastFeeding(childId);
    this.sinceText = since < 0 ? '还没有记录' : this.humanize(since);

    // 计时中：startTime > 0 且 endTime = 0
    const rows = await db.rows(
      `SELECT startTime, endTime FROM feedings
       WHERE childId = ? AND deleted = 0 AND startTime > 0 AND endTime = 0
       ORDER BY startTime DESC LIMIT 1`, [childId]);
    if (rows.length > 0) {
      this.ongoingStart = rows[0]['startTime'] as number;
      this.elapsedText = this.humanize(Date.now() - this.ongoingStart);
    } else {
      this.ongoingStart = 0;
      this.elapsedText = '';
    }
  }

  humanize(ms: number): string {
    const totalMin = Math.floor(ms / 60000);
    if (totalMin < 60) {
      return `${totalMin}分钟`;
    }
    const h = Math.floor(totalMin / 60);
    const m = totalMin % 60;
    if (h < 24) {
      return `${h}小时${m}分`;
    }
    return `${Math.floor(h / 24)}天${h % 24}小时`;
  }

  async startFeeding(): Promise<void> {
    const db = AppDb.get();
    const childId = await db.currentChildId();
    const now = Date.now();
    await db.exec(
      `INSERT INTO feedings (childId, timestamp, type, amountMl, startTime, endTime,
       lastSwitchAt, pausedAt, elapsedSec, syncId, deleted)
       VALUES (?, ?, 'breast', NULL, ?, 0, ?, 0, 0, ?, 0)`,
      [childId, now, now, now, newSyncId()]);
    await this.refresh();
  }

  async finishFeeding(): Promise<void> {
    const db = AppDb.get();
    const childId = await db.currentChildId();
    const now = Date.now();
    const elapsed = Math.floor((now - this.ongoingStart) / 1000);
    await db.exec(
      `UPDATE feedings SET endTime = ?, elapsedSec = ?, timestamp = ?
       WHERE childId = ? AND deleted = 0 AND startTime > 0 AND endTime = 0`,
      [now, elapsed, now, childId]);
    await this.refresh();
  }

  async quickBottle(): Promise<void> {
    const db = AppDb.get();
    const childId = await db.currentChildId();
    const now = Date.now();
    await db.exec(
      `INSERT INTO feedings (childId, timestamp, type, amountMl, startTime, endTime,
       lastSwitchAt, pausedAt, elapsedSec, syncId, deleted)
       VALUES (?, ?, 'bottle', 120, 0, 0, 0, 0, 0, ?, 0)`,
      [childId, now, newSyncId()]);
    await this.refresh();
  }

  build() {
    Scroll() {
      Column({ space: 12 }) {
        // 距上次喂奶
        Column({ space: 6 }) {
          Text('距上次喂奶')
            .fontSize(13)
            .fontColor('#8A7378')
          Text(this.sinceText)
            .fontSize(30)
            .fontWeight(FontWeight.Bold)
            .fontColor('#3A2B2F')
        }
        .alignItems(HorizontalAlign.Start)
        .width('100%')
        .padding(18)
        .backgroundColor('#FFFFFF')
        .borderRadius(20)

        // 今日汇总
        Text(this.summary)
          .fontSize(14)
          .fontColor('#3A2B2F')
          .width('100%')
          .padding(16)
          .backgroundColor('#FFFFFF')
          .borderRadius(20)

        // 喂奶计时
        Column({ space: 10 }) {
          Text(this.ongoingStart > 0 ? `正在喂奶中 · ${this.elapsedText}` : '喂奶计时')
            .fontSize(16)
            .fontWeight(FontWeight.Medium)
            .fontColor('#3A2B2F')
          Row({ space: 10 }) {
            Button(this.ongoingStart > 0 ? '结束' : '开始喂奶')
              .layoutWeight(1)
              .height(46)
              .fontSize(16)
              .backgroundColor('#E8829B')
              .onClick(() => {
                if (this.ongoingStart > 0) {
                  this.finishFeeding();
                } else {
                  this.startFeeding();
                }
              })
            Button('补记 120ml')
              .height(46)
              .fontSize(14)
              .backgroundColor('#FBE3E9')
              .fontColor('#C9647C')
              .onClick(() => {
                this.quickBottle();
              })
          }
          .width('100%')
        }
        .width('100%')
        .padding(18)
        .backgroundColor('#FFFFFF')
        .borderRadius(20)

        Text('⚠️ 鸿蒙版为初版：计时、汇总、局域网同步内核已移植，报告/主题等进阶功能为买断项。')
          .fontSize(12)
          .fontColor('#8A7378')
          .width('100%')
      }
      .width('100%')
      .padding(16)
      .alignItems(HorizontalAlign.Start)
    }
    .width('100%')
    .height('100%')
  }
}
