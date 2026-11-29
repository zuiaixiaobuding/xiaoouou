import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';

/**
 * 免费 / 买断（一次性）功能开关。
 *
 * 免费：记录、时间轴、日记、提醒、局域网同步、导出备份
 * 买断：多宝宝、成长报告导出、主题包、音频备忘
 *
 * 价格建议：¥28（首月惊喜价 ¥18），一次买断、永久可用、不含订阅。
 */
export const PRO_PRICE_YUAN: number = 28;

export enum ProFeature {
  /** 多宝宝 */
  MULTI_CHILD = 'multi_child',
  /** 成长报告（PDF/图片导出） */
  GROWTH_REPORT = 'growth_report',
  /** 主题包 / 自定义背景 */
  THEMES = 'themes',
  /** 音频备忘 */
  AUDIO_NOTE = 'audio_note'
}

const STORE_NAME = 'app_settings';
const KEY_PRO = 'pro_unlocked';

export class Pro {
  private static store: preferences.Preferences | null = null;

  static async init(context: common.UIAbilityContext): Promise<void> {
    if (Pro.store === null) {
      Pro.store = await preferences.getPreferences(context, { name: STORE_NAME });
    }
  }

  static async isPro(): Promise<boolean> {
    if (Pro.store === null) {
      return false;
    }
    return (await Pro.store.get(KEY_PRO, false)) as boolean;
  }

  /** 某个功能是否可用（免费功能直接 true）。 */
  static async isAllowed(feature: ProFeature): Promise<boolean> {
    const pro = await Pro.isPro();
    if (pro) {
      return true;
    }
    // 免费版的能力上限：多宝宝只看 1 个、报告/主题/音频不可用
    return false;
  }

  /**
   * 购买入口。
   *
   * 上架前需要：
   * 1) 在 AppGallery Connect 创建「应用内购买」商品（类型：消耗型/非消耗型，这里用非消耗型一次性买断）；
   * 2) 引入 IAP Kit：`import { iap } from '@kit.IAPKit';`
   * 3) createPurchase → 校验 purchaseToken（服务端或端侧校验）→ 写本地 KEY_PRO = true。
   *
   * 当前实现只是把状态写本地，用于跑通"免费/付费"的界面分叉，**不能直接上线**。
   */
  static async purchase(context: common.UIAbilityContext): Promise<boolean> {
    if (Pro.store === null) {
      await Pro.init(context);
    }
    // TODO: 接入 IAP Kit 的 createPurchase + 订单校验
    if (Pro.store !== null) {
      await Pro.store.put(KEY_PRO, true);
      await Pro.store.flush();
    }
    return true;
  }

  static async restore(): Promise<boolean> {
    return await Pro.isPro();
  }
}
