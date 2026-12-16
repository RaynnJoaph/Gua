# Gua DataChannel 通信协议规范（v1）

本规范是 Android / Web / iOS 三端互通的唯一真理源。所有报文均通过阿里云 ARTC `DataChannel` 传输，无自建后端。

---

## 1. 底层硬约束与发送控制

- **ARTC DataChannel 上限**：单包 `1024 B`、`60 包/秒`、`30 KB/s`。
- **依赖音频流**：闭麦必须使用 `muteLocalMic(true)` 推静音帧，禁止停止音频推流导致 DataChannel 断链。
- **禁止消息分片**：协议不含分片层。单条 `text` 正文硬限制 UTF-8 字节数 **`<= 680 B`**，确保整包序列化体积 **`<= 900 B`**。
- **优先级限速队列**：客户端所有发包统一走单一发送队列，限速上限 **`20 KB/s`、`30 包/秒`**：
  - `HIGH`：`chat`
  - `NORMAL`：`presence`（队列内只保留最新一条，旧心跳覆盖丢弃）、`sync_req`
  - `LOW`：`sync_res`（每批 `<= 880 B`，发送间隔 `>= 50 ms`）
- **编解码扩展**：序列化抽象为 `PacketCodec`，默认 JSON UTF-8（解析端必须开启 `ignoreUnknownKeys = true`）。

---

## 2. 统一信封（DcPacket）

```json
{
  "v": 1,
  "k": "presence | chat | sync_req | sync_res",
  "uid": "u_8f3a2c",
  "ts": 1765800000000,
  "d": {}
}
```

| 字段 | 类型 | 说明 |
| :--- | :--- | :--- |
| `v` | `Int` | 协议版本号，当前固定 `1` |
| `k` | `String` | 报文类型：`presence` / `chat` / `sync_req` / `sync_res` |
| `uid` | `String` | 发送端唯一短 ID（与 ARTC `userId` 一致） |
| `ts` | `Long` | 发送端毫秒级 Unix 时间戳 |
| `d` | `Object` | 具体载荷 |

---

## 3. 四类报文契约

### 3.1 `presence`（3 秒纯定时心跳）

- 单一 **3 秒定时器**持续广播，不做改名/开播额外事件触发。
- 超过 **10 秒**未收到某 `uid` 的心跳，或收到 `onRemoteUserOffLineNotify(uid)`，立即清理其在线与直播状态。

```json
{
  "v": 1,
  "k": "presence",
  "uid": "u_8f3a",
  "ts": 1765800000000,
  "d": {
    "name": "老王",
    "avatar": 0,
    "joinedAt": 1765799100000,
    "liveStream": "laowang"
  }
}
```

- `avatar`：预设头像索引 `0..7`（见 `shared/avatars/manifest.json`）。
- `liveStream`：可选字符串；非空即表示正在直播（无标题字段），观众端以此拼接 RTS 拉流地址。

### 3.2 `chat`（仅 2 种消息类型）

#### 类型 A：`text`（纯文字 + 行内自定义表情）

```json
{
  "v": 1,
  "k": "chat",
  "uid": "u_8f3a",
  "ts": 1765800012345,
  "d": {
    "id": "01JEXX9K2M8F3A001",
    "name": "老王",
    "avatar": 0,
    "type": "text",
    "body": {
      "text": "快上线::heart::"
    }
  }
}
```

- 行内自定义表情正则：`::([a-zA-Z0-9_-]{1,24})::`（编码定义见 `shared/emojis/manifest.json`）。
- 若去首尾空白后仅含单个 `::code::`，UI 自动放大渲染；未识别的编码原样显示文本。
- 横屏全屏弹幕**仅消费 `type == "text"`**，严格过滤所有 `file` 类型。

#### 类型 B：`file`（通用阿里云 OSS 附件）

```json
{
  "v": 1,
  "k": "chat",
  "uid": "u_8f3a",
  "ts": 1765800023456,
  "d": {
    "id": "01JEXX9K2M8F3A002",
    "name": "老王",
    "avatar": 0,
    "type": "file",
    "body": {
      "kind": "image",
      "url": "https://bucket.oss-cn-hangzhou.aliyuncs.com/gua/20261215/a1b2.webp",
      "fileName": "boss.webp",
      "mime": "image/webp",
      "size": 524280,
      "w": 1920,
      "h": 1080,
      "dur": 0
    }
  }
}
```

- `kind`：`image` | `gif` | `video` | `file`。
- 每条消息 `id` 全局唯一，客户端本地数据库以 `id` 为主键幂等去重（`IGNORE`）。

### 3.3 `sync_req` & `sync_res`（端对端历史同步）

- 同步窗口：**最近 10 分钟 ∩ 上限 100 条**。
- 进房后等待 `3.5 秒` 收集 `presence`，从在线好友中挑选 **`joinedAt` 最小**（相同则 `uid` 字典序最小）的唯一好友作为 `targetUid` 发送 `sync_req`。
- `sinceTs = max(本地该房最新消息时间, now - 630_000L)`（多留 30 秒余量容忍时钟偏差）。
- 仅 `myUid == req.targetUid` 的客户端响应：查本地库 `ts >= sinceTs` 最新最多 `limit` 条，按每包 `<= 880 B` 打包为若干 `sync_res` 以 `LOW` 优先级每 `50 ms` 发送 1 批。
- 若 `3 秒` 未收到任何 `sync_res`，顺延向次久在线好友重试（最多重试 `2 次`）。

```json
{
  "v": 1,
  "k": "sync_req",
  "uid": "u_2c91",
  "ts": 1765800600000,
  "d": {
    "reqId": "s_7712",
    "targetUid": "u_8f3a",
    "sinceTs": 1765799970000,
    "limit": 100
  }
}
```

```json
{
  "v": 1,
  "k": "sync_res",
  "uid": "u_8f3a",
  "ts": 1765800600120,
  "d": {
    "reqId": "s_7712",
    "toUid": "u_2c91",
    "idx": 1,
    "tot": 3,
    "items": [
      {
        "id": "01JEXX9K2M8F3A001",
        "uid": "u_8f3a",
        "ts": 1765800012345,
        "name": "老王",
        "avatar": 0,
        "type": "text",
        "body": { "text": "快上线::heart::" }
      }
    ]
  }
}
```
