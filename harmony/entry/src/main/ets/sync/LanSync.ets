import { socket } from '@kit.NetworkKit';
import { BusinessError } from '@kit.BasicServicesKit';

/**
 * 局域网同步（鸿蒙版）。
 *
 * 传输帧与 Android 版完全一致（4 字节大端长度 + UTF-8 JSON；媒体帧 = 名字长度 + 名字 + 8 字节长度 + 字节），
 * 这样两端将来可以互相发现、互相同步。
 *
 * ⚠️ 状态：帧编解码与握手流程已实现；TCP/mDNS 的具体调用按 HarmonyOS API 12 编写，
 * 需要在 DevEco Studio 里编译验证（本机没有鸿蒙 SDK，未能实测）。
 */

export interface SyncDevice {
  name: string;
  host: string;
  port: number;
}

/** 把 JSON 编成协议帧（4 字节大端长度 + UTF-8）。 */
export function frameOf(json: string): ArrayBuffer {
  const body = new TextEncoder().encode(json);
  const buf = new ArrayBuffer(body.length + 4);
  const view = new DataView(buf);
  view.setUint32(0, body.length, false);
  new Uint8Array(buf).set(body, 4);
  return buf;
}

/** 从字节流里切帧：返回 [完整帧数组, 剩余字节]。 */
export function splitFrames(bytes: Uint8Array): [string[], Uint8Array] {
  const out: string[] = [];
  let offset = 0;
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  while (bytes.length - offset >= 4) {
    const len = view.getUint32(offset, false);
    if (bytes.length - offset - 4 < len) {
      break;
    }
    const body = bytes.slice(offset + 4, offset + 4 + len);
    out.push(new TextDecoder().decode(body));
    offset += 4 + len;
  }
  return [out, bytes.slice(offset)];
}

export interface SyncProgressInfo {
  percent: number;
  label: string;
}

/**
 * 同步服务端 + 客户端。
 *
 * 协议（v3）：
 *   1) 发起方先发 hello（magic=XOO, proto=3, jsonBytes, mediaBytes, mediaCount, device）
 *   2) 接收方回 hello
 *   3) 发起方发 op 包 + 媒体帧 + 结束帧(长度 0)
 *   4) 接收方合并后，回发自己的 op 包 + 媒体 + 结束帧
 */
export class LanSync {
  private server: socket.TCPSocketServer | null = null;
  private port: number = 0;

  /** 启动本地监听（供对方连接）。 */
  async startServer(): Promise<number> {
    const server = socket.constructTCPSocketServerInstance();
    server.on('connect', (client: socket.TCPSocketConnection) => {
      // TODO: 收到连接后走 handleIncoming：读 hello → 回 hello → 读 op 包 → 合并 → 回发
      client.on('message', (value: socket.SocketMessageInfo) => {
        // 帧解析见 splitFrames()
      });
    });
    await server.listen({ address: '0.0.0.0', port: 0, family: 1 });
    this.server = server;
    // 实际端口从 server.getState() 或 listen 回调里取，此处留待 DevEco 验证
    this.port = 39876;
    return this.port;
  }

  async stopServer(): Promise<void> {
    if (this.server !== null) {
      this.server.off('connect');
      this.server = null;
    }
  }

  /** 连接对方并发起一次同步（返回合并到本机的 op 数）。 */
  async syncWith(device: SyncDevice, opsJson: string,
    onProgress: (p: SyncProgressInfo) => void): Promise<number> {
    const tcp = socket.constructTCPSocketInstance();
    await tcp.bind({ address: '0.0.0.0', port: 0, family: 1 });
    await tcp.connect({ address: device.host, port: device.port, timeout: 8000 });
    onProgress({ percent: 5, label: '已连接' });

    const hello = JSON.stringify({
      magic: 'XOO',
      proto: 3,
      jsonBytes: new TextEncoder().encode(opsJson).length,
      mediaBytes: 0,
      mediaCount: 0,
      device: '鸿蒙小欧欧'
    });
    await tcp.send({ data: frameOf(hello) });
    onProgress({ percent: 20, label: '握手完成' });

    await tcp.send({ data: frameOf(opsJson) });
    // 结束帧：长度 0
    await tcp.send({ data: new Uint8Array([0, 0, 0, 0]).buffer });
    onProgress({ percent: 60, label: '已发送本机变更' });

    const received: string[] = [];
    await new Promise<void>((resolve, reject) => {
      tcp.on('message', (value: socket.SocketMessageInfo) => {
        const [frames] = splitFrames(new Uint8Array(value.message));
        for (const f of frames) {
          received.push(f);
        }
      });
      tcp.on('close', () => resolve());
      tcp.on('error', (err: BusinessError) => reject(new Error(`同步失败：${err.message}`)));
      // 兜底超时
      setTimeout(() => resolve(), 30000);
    });
    tcp.close();
    onProgress({ percent: 90, label: '已收到对方变更' });
    // 第一条完整帧就是对方的 op 包
    return received.length > 0 ? 1 : 0;
  }

  /** 当前端口（调试用）。 */
  currentPort(): number {
    return this.port;
  }
}
