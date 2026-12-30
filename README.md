# TotemDiscordBridge

**0.1.16 · Minecraft 26.4** · [GitHub Releases](https://github.com/Yunitrish006006/TotemDiscordBridge/releases) · [更新紀錄](CHANGELOG.md)

TotemDiscordBridge 將 Minecraft 聊天、玩家動態、管理稽核、公開事件與
伺服器狀態送到外部 Worker，再由 Worker 轉送 Discord Webhook 或 Bot
頻道。

```text
Minecraft Server → TotemDiscordBridge → Worker → Discord
```

目前版本為 **0.1.16**，需要 TotemCore `>=0.7.23 <0.8.0`。

## 安裝

升級時請移除舊版，將 `totem-discord-bridge-0.1.16.jar` 與下列相依模組放進 `mods`。

Server 放入：

1. Fabric API `0.169.4+26.4`
2. [TotemCore](https://github.com/Yunitrish006006/TotemCore/releases/tag/v0.7.25) `0.7.25`
3. TotemDiscordBridge `0.1.16`

需要遊戲內設定 GUI 的管理員 Client 也必須安裝相同三個 JAR。只用
設定檔與 Server 指令時，一般玩家 Client 不需要 Bridge。

| 項目 | 需求 |
| --- | --- |
| Minecraft | 26.4 |
| Fabric Loader | 0.20.1+ |
| Java | 25+ |
| 必要 Totem 模組 | `totem-core >=0.7.23 <0.8.0` |

Bridge 不要求 Remnant、Automata、Nexus 或 Locksmith。舊整合 JAR 不應再與
獨立 TotemDiscordBridge 並用。

## 第一次設定

第一次啟動會建立：

```text
config/discord-bridge.json
```

預設內容：

```json
{
  "enabled": false,
  "workerUrl": "",
  "apiKey": "",
  "channels": []
}
```

設定步驟：

1. 部署可接受 Bridge API 的 HTTPS Worker。
2. 在 Worker 設定 `MC_API_KEY`，並配置 Discord Webhook 或 Bot Token。
3. 將 Worker URL 與相同 API Key 填入設定檔。
4. 設定 `enabled` 為 `true`。
5. 執行 `/discordbridge reload`，或重新啟動 Server。

`workerUrl` 結尾不需要 `/`。Bridge 使用：

| Endpoint | 用途 |
| --- | --- |
| `POST /api/mc/chat` | 聊天、玩家與公開事件 |
| `POST /api/mc/server/status` | 開服、關服與健康狀態 |
| `POST /api/mc/presence` | 只更新 Bot 狀態，不建立頻道訊息 |
| `POST /api/mc/players/bind` | 以登入玩家 UUID 驗證一次性綁定碼 |
| `GET /api/mc/players/<uuid>` | 查詢登入玩家自己的綁定狀態 |
| `DELETE /api/mc/players/<uuid>` | 解除登入玩家自己的綁定 |

每個請求都帶 `X-API-Key`；Worker 必須使用與 Server 相同的 secret 驗證。
帳號綁定端點在非本機環境只接受 HTTPS；HTTP 僅供 `localhost`／loopback 開發測試。

### 玩家帳號綁定

一般玩家 Client 不需要安裝模組。綁定流程使用 Server 指令，且不需要管理員權限：

```text
# 先在 Discord 執行
/bind <mc_username>

# 再由同一個 Minecraft 帳號登入並執行
/discordlink verify <8-character-code>
/discordlink status
/discordlink unlink
```

模組只採用 `CommandSourceStack` 對應的登入玩家 UUID 與名稱，不接受玩家自行填寫
UUID。Worker 請求在專用背景執行緒執行，結果回到 Server thread 後才傳送系統訊息，
不阻塞 Server tick。驗證碼不會出現在 Bridge log，也不會經過普通聊天轉送路徑。

### 定時刪除政策

刪除決定權只存在於 TotemDiscordBridge 模組。模組會對下列通知附加
`delete_after_seconds: 600`：

- `player_join`
- `player_first_join`
- `player_leave`
- `death_backpack_created`
- `death_backpack_recovered`
- `POST /api/mc/server/status` 產生的狀態通知

Worker 不依事件名稱維護另一份白名單，只驗證並執行模組送出的刪除秒數。
未帶 `delete_after_seconds` 的聊天、死亡、進度與管理稽核等通知永久保留。

### Bot 在線人數狀態

Bridge 模組決定並送出完整的 `discord_presence` 指令；Worker 只驗證、保存，
再原樣轉成 Discord Gateway Presence。伺服器在線時顯示
`目前人數/最大人數 人在線`（例如 `3/20 人在線`），正常關服後顯示
`伺服器離線`。玩家加入或離開會在該 Server tick 結束後更新一次，並使用
`POST /api/mc/presence`，不會因此在 Discord 頻道多送狀態訊息。

請依本模組隨附的 Worker 設定與部署文件設定 Cloudflare Worker。

## 遊戲內設定

需要管理員權限：

```text
/discordbridgeui
/discordbridge reload
/discordbridge set <enabled> <workerUrl> <apiKey>
```

`/discordbridgeui` 是 Client command；Server 仍會重新驗證玩家權限才
回傳設定。GUI 不顯示既有 API Key，金鑰欄留空儲存會保留原值。

### 多頻道

```text
/discordbridge channel add <channelId> <name>
/discordbridge channel remove <channelId>
/discordbridge channel list
```

- Channel ID 必須是 17–20 位 Discord snowflake。
- 最多設定 10 個頻道。
- Worker 有 Bot Token 時可送到指定頻道；否則應回退至 Webhook。

## 會轉送的內容

- 玩家聊天、首次加入、加入與離開。
- 玩家死亡、Boss 擊殺、進度、Raid 與村民升級。
- Ban、Pardon、Whitelist、Kick、難度與 Gamerule 管理稽核。
- Server 開啟／關閉、低 TPS 與恢復通知。
- 透過 TotemCore event bus 收到的死亡背包、公開 Space Unit 與功能模組
  管理稽核事件。

Bridge 啟動時會自行註冊 subscriber；各功能模組不存在或沒有發布事件時，
對應通知會安全停用，不需要額外接線。

進度翻譯會先讀取所有已載入模組的 `en_us`，再載入 `es_es`，最後以
`zh_tw` 覆寫，因此 Discord 輸出固定以繁中為最高優先，英文仍是完整的
回退基底，西班牙文資源也會保留供遊戲原生語系使用。原版繁中語言檔不再
內嵌於模組；Server 首次載入時會依目前 Minecraft 版本下載並驗證 Mojang
官方 `zh_tw` 資產，之後使用版本化快取。

管理員的遊戲內設定畫面另外提供 `en_us`、`es_es`、`ja_jp` 與 `zh_tw`
資源；這不會改變 Discord 對外訊息固定以繁中為最高優先的行為。

## 安全注意

- 不要提交真實 `apiKey`、Webhook URL 或 Bot Token。
- 不要在 issue、log 或截圖中公開完整設定檔。
- 一般玩家不能讀取 Worker URL、API Key 或頻道列表。
- 管理稽核不轉送完整指令原文。
- 死亡背包與 Space Unit 通知不包含座標或物品內容。
- 設定缺漏或 Worker 失敗時 Bridge 會停用／異步失敗，不應阻塞 Server
  tick。

## 疑難排解

| 問題 | 檢查 |
| --- | --- |
| 啟動後自動停用 | `enabled=true` 時 URL 與 API Key 都不可空白 |
| HTTP 401／403 | Worker 的 `MC_API_KEY` 是否完全相同 |
| 沒有 Discord 訊息 | Worker endpoint、Webhook／Bot Token 與頻道權限 |
| GUI 無法開啟 | Client 是否安裝模組、玩家是否有管理員權限 |
| 部分頻道失敗 | Channel ID 格式、Bot 權限與 10 頻道上限 |

## 開發與建置

```bash
./gradlew build
```

輸出位於 `build/libs/`。Bridge 可在只有 Fabric API 與 TotemCore 的
Dedicated Server 啟動；所有權與相容界線見
[EXTRACTION.md](EXTRACTION.md)。
