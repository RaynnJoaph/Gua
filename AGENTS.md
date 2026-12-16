# AGENTS.md — Gua 项目开发指南与硬约束

本文件面向 AI 编程助手，定义了 Gua 项目的架构红线、通信协议契约、UI 原则及多端 Monorepo 协作规范。所有代码修改必须严格遵守以下约束，不得擅自引入超出需求范围的复杂度。

---

## 1. 项目定位与架构红线

- **用户规模**：4～5 名完全受信任的好友，打开即进房语音与看游戏直播，不用于日常全天挂机文字聊天。
- **彻底零自建后端**：严禁引入任何自建业务服务器、数据库服务、商业 IM SDK 或 Webhook 回调服务。
- **免登录 / 端侧身份**：无账号、无密码、无登录注册流程。身份信息仅存于端侧本地（本地生成的短 `uid`、昵称、预设头像编号 `0..7`）。
- **消息纯端侧存储**：所有聊天消息仅存于各自设备本地（Android 用 Room，Web 用 IndexedDB，iOS 用 SQLite/SwiftData）。
- **密钥管理**：阿里云 ARTC / RTS / OSS 密钥**必须通过本地未追踪配置文件（如 `local.properties` / `.env.local`）在构建期注入**，严禁硬编码到源码、严禁提交真实密钥到 Git、严禁在面向用户的 App 界面中提供云配置页面。

---

## 2. 多端 Monorepo 目录边界与演进原则

项目当前仅实现 `android/`，但目录和契约必须天然支持后续无缝扩展 `web/` 和 `ios/`，且三端在同一房间内**必须 100% 协议互通**：

```text
Gua/
├── README.md                 # 面向人类的项目简介（禁止写入给 AI 的规则）
├── AGENTS.md                 # 本文件：AI 协作规范与项目硬约束
├── specs/                    # 跨端唯一真理源（协议、签名算法、UI 规范）
│   ├── protocol.md           # ARTC DataChannel 通信协议契约
│   ├── signing.md            # ARTC Token & 直播 URL A 类鉴权算法与测试向量
│   └── design.md             # 跨端界面交互与视觉规范
├── shared/                   # 跨端共享静态资源与协议测试样例
│   ├── avatars/              # 8 套固定预设头像 SVG 源与 manifest.json (id: 0..7)
│   ├── emojis/               # 自定义行内表情资源与 manifest.json (::code::)
│   └── protocol-fixtures/    # 合法/边界报文 JSON 测试样例（三端单测共用）
├── android/                  # [一期] Android 原生客户端 (Kotlin + Jetpack Compose + Room)
├── web/                      # [二期预留] Web 客户端 (TypeScript + React + ARTC/RTS Web SDK)
└── ios/                      # [三期预留] iOS 原生客户端 (Swift + SwiftUI + ARTC/RTS iOS SDK)
```

**跨端约束**：
1. 任何协议字段、签名算法、头像编号或表情编码的修改，必须先更新 `specs/` 与 `shared/`，再同步各端实现。
2. 序列化层应抽象为 `PacketCodec` 接口（`encode`/`decode`），当前默认使用 JSON（`ignoreUnknownKeys = true`），保留无痛切换二进制（如 Protobuf）的扩展点。

---

## 3. 通信协议硬约束（基于阿里云 ARTC DataChannel）

### 3.1 底层限制与发包控制
- ARTC DataChannel 硬上限：单包 `1024 B`、`60 包/秒`、`30 KB/s`，且依赖推流端有音频流（闭麦必须使用 `muteLocalMic(true)` 推静音帧，禁止停止推流导致 DataChannel 失效）。
- **禁止消息分片**：不实现任何分片/重组状态机。通过输入校验硬限制单条文本 UTF-8 字节数 `<= 680 B`（注意按 UTF-8 字节而非 `String.length` 计算，防止多字节 Unicode / Emoji 截断或超包），确保整包序列化体积 `<= 900 B`。
- **优先级限速队列**：所有发包经过单一队列，限速保守设为 `20 KB/s`、`30 包/秒`；优先级 `chat (HIGH)` > `presence / sync_req (NORMAL)` > `sync_res (LOW)`。

### 3.2 四类报文（信封字段：`v`, `k`, `uid`, `ts`, `d`）
1. **`presence`（3 秒纯定时心跳）**：
   - 仅运行单一 3 秒定时器持续广播自身状态，**不要做**改名/开播额外事件补发逻辑。
   - 载荷：`{ "name": String, "avatar": Int (0..7), "joinedAt": Long, "liveStream": String? }`。
   - **无直播标题字段**；`liveStream != null` 即表示正在直播，支持多人同时开播。
   - 超过 10 秒未收到心跳或收到 `onRemoteUserOffLineNotify` 时清理在线与直播状态。
2. **`chat`（仅 2 种消息类型）**：
   - `type = "text"`：纯文字，支持行内自定义表情语法 `::([a-zA-Z0-9_-]{1,24})::`（如 `你好::heart::`）；若去空格后仅含单个表情编码，UI 可自动放大渲染。
   - `type = "file"`：通用阿里云 OSS 附件，统一覆盖 `kind` 为 `image` / `gif` / `video` / `file`，报文只传 OSS 链接与元数据（`url`, `fileName`, `mime`, `size`, `w`, `h`, `dur`）。
   - 每条消息带全局唯一 `id`（ULID/UUID），端侧本地库主键去重。
3. **`sync_req` & `sync_res`（端对端历史同步）**：
   - 同步窗口：**最近 10 分钟 ∩ 上限 100 条**（请求 `sinceTs` 往前多留 30 秒容忍时钟偏差）。
   - **单主应答防风暴**：请求方从 `presence` 中选 `joinedAt` 最早（在线最久）的 1 位好友作为 `targetUid`，仅该端分批（每包 `<= 880 B`、每 50ms 1 包、`LOW` 优先级）返回 `sync_res`；3 秒无响应顺延重试次久在线好友（最多 2 次）。

---

## 4. Android 音频与原生实现规范

- **固定媒体音频通道**：**放弃蓝牙耳机自带麦克风采集**，进房前固定设置 `setAudioProfile(AliRtcEngineHighQualityMode, AliRtcSceneMusicMode)`，使 ARTC 语音与 RTS 播放器统一输出至 Android `STREAM_MUSIC` 通道（蓝牙耳机保持 A2DP 立体声高音质，麦克风用手机机身麦 + 软件 3A）。
- **防焦点抢占**：禁止 AliPlayer 申请独占 `AUDIOFOCUS_GAIN`，防止 Android 12+ 在开播瞬间压低或静音 ARTC 语音。
- **双轨独立音量**：软件层独立调节 ARTC 语音音量（`setPlayoutVolume`）与 AliPlayer 直播音量（`setVolume`），不做系统扬声器/听筒切换按钮。
- **后台保活**：进房时启动 Android `Foreground Service`（`microphone` + `mediaPlayback`）并在通知栏提供闭麦/退房操作；退房时务必彻底 `leaveChannel()` 并停止前台服务，避免后台空跑 ARTC 计费。

---

## 5. UI / UX 极简硬约束

- **禁止开发术语泄露到成品 UI**：界面上不得出现 `ARTC`、`RTS`、`OSS`、`WHIP`（OBS 推流弹窗内复制地址处除外）、`H.264`、`Room`、计费提示或延迟调试角标等开发期文案。
- **首屏（进房入口）**：仅包含 8 套本地预设卡通头像选择、昵称输入、空白临时房间号输入框（支持随机生成，**不保存最近访问房间历史**）、进房默认开麦开关、「进入房间」按钮。
- **房间主屏**：
  - **顶栏**：左上 `←` 返回键直接退出房间；房间号文本 + 在线人数（**不显示房间 `#` 头像图标**）；右侧仅放「麦克风」与「闭耳」图标按钮。
  - **无顶部直播横幅、无底部语音控制栏、无扬声器/听筒切换**。
  - **消息流**：所有消息（含自己发送的消息）**统一左对齐**展示。
  - **右侧浮动语音列**：紧凑小头像竖排悬浮，严格限定在消息列表区域内，**绝不可遮挡底部输入框**；带直播红标的头像点击直接拉流或切换主播视角，支持折叠/展开。
  - **输入栏与 `+` 折叠面板**：左侧 `+` 展开包含「图片」「文件」「开播」（点击「开播」以房内底部弹窗展示 OBS 推流地址复制与开关状态）。
- **看播与横屏弹幕**：
  - 竖屏顶部 16:9 画面 + 双轨音量抽屉 + 静音 + 全屏按钮，下方继续聊天。
  - 横屏全屏弹幕层**必须严格过滤非文字消息**（仅消费 `type == "text"`，忽略所有 `file` 类型），右侧保留迷你浮动头像供快速切主播。

---

## 6. 代码与协作纪律

- 优先保持代码简洁直接，避免不必要的抽象层和第三方重型依赖。
- 修改核心签名、协议编解码、UTF-8 长度校验、历史同步逻辑时必须补充单元测试。
- 不要在 `README.md` 中写入面向 AI 的指令；所有给 AI 的规则统一维护在 `AGENTS.md`。
