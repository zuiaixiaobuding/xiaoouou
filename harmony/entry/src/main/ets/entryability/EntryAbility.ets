import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { window } from '@kit.ArkUI';
import { AppDb } from '../data/Db';
import { Pro } from '../pay/Pro';

export default class EntryAbility extends UIAbility {
  onCreate(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    console.info('[小欧欧] onCreate');
  }

  async onWindowStageCreate(windowStage: window.WindowStage): Promise<void> {
    const ctx = this.context;
    await AppDb.get().init(ctx);
    await Pro.init(ctx);
    // 首启补种：把已有记录录成 op，保证老数据也能参与同步
    await AppDb.get().exec(
      "INSERT OR IGNORE INTO children (nickname, birthDate, gender) VALUES ('宝宝', ?, '未知')",
      [Date.now()]);

    windowStage.loadContent('pages/Index', (err) => {
      if (err.code) {
        console.error(`[小欧欧] loadContent failed: ${err.code}`);
      }
    });
  }

  onWindowStageDestroy(): void {
    console.info('[小欧欧] onWindowStageDestroy');
  }

  onForeground(): void {
    console.info('[小欧欧] onForeground');
  }

  onBackground(): void {
    console.info('[小欧欧] onBackground');
  }
}
