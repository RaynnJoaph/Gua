# 阿里云签名算法规范与跨端测试向量

Android（Kotlin）、Web（TypeScript）、iOS（Swift）三端必须严格遵守本算法并通过相同测试向量，确保同一房间内 ARTC 入会与 RTS/WHIP 推拉流 100% 互通。

---

## 1. ARTC 单参数 Base64 Token

### 1.1 算法
1. 取过期时间戳 `timestamp`（Unix 秒级，默认当前时间 `+ 24 * 3600`），`nonce = ""`。
2. 拼接原始串：`raw = appId + appKey + channelId + userId + nonce + timestamp`。
3. 计算 SHA-256 并转为 64 位小写十六进制字符串 `token = sha256Hex(raw)`。
4. 构造 JSON（字段名全部小写）：
   ```json
   {"appid":"<appId>","channelid":"<channelId>","userid":"<userId>","nonce":"","timestamp":1699423634,"token":"<token>"}
   ```
5. 对 JSON UTF-8 字节做标准 Base64（无换行）得到 `base64Token`。

### 1.2 标准测试向量（阿里云官方文档验证）
- 输入：
  - `appId = "abc"`
  - `appKey = "abckey"`
  - `channelId = "abcChannel"`
  - `userId = "abcUser"`
  - `nonce = ""`
  - `timestamp = 1699423634L`
- 预期 `token`（SHA-256 hex）：
  - `3c9ee8d9f8734f0b7560ed8022a0590659113955819724fc9345ab8eedf84f31`

---

## 2. 阿里云视频直播 A 类 URL 鉴权（OBS WHIP 推流 & RTS 拉流）

### 2.1 算法
1. 路径：`uri = "/<appName>/<streamName>"`（不含协议、域名与查询参数）。
2. 取过期时间戳 `timestamp`（Unix 秒级，默认当前时间 `+ 3600`），`rand = "0"`（或不含 `-` 的随机字母数字串），`uid = "0"`。
3. 拼接签名原文：`sstring = "<uri>-<timestamp>-<rand>-<uid>-<authKey>"`。
4. 计算 MD5 并转为 32 位小写十六进制：`md5hash = md5Hex(sstring)`。
5. 鉴权参数：`auth_key = "<timestamp>-<rand>-<uid>-<md5hash>"`。
6. 拼装最终地址：
   - **OBS WHIP 推流地址**：`https://<pushDomain>/<appName>/<streamName>?auth_key=<auth_key>`
     - OBS Studio 30+ 中：服务选 `WHIP`，服务器填此地址，Bearer Token 留空。
   - **RTS 2.0 拉流地址**：`artc://<playDomain>/<appName>/<streamName>?auth_key=<auth_key>`

### 2.2 标准测试向量
- 输入：
  - `uri = "/gua/laowang"`
  - `timestamp = 1765803600L`
  - `rand = "0"`
  - `uid = "0"`
  - `authKey = "testLiveKey123"`
- 签名原文：`/gua/laowang-1765803600-0-0-testLiveKey123`
- 预期 `md5hash`：`md5Hex("/gua/laowang-1765803600-0-0-testLiveKey123")`（各端单测需与标准 MD5 校验一致）
