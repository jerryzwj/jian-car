# 简·车乐（海豹车机版）

为比亚迪海豹 12.8 寸中控（1920×1080 横屏 / Android 12）做的横屏车载音乐播放器。音源走 `music.op.wiki` 聚合接口，**支持方向盘切歌**。

- 包名：`com.jerryzwj.jiancar`
- 版本：1.0.8（release，8.88 MB）
- 源码：`D:\code\jian-car\android`
- 成品：`D:\code\已编译\jian-car\android\简·车乐-1.0.8.apk`
- 仓库：https://github.com/jerryzwj/jian-car
- 下载：https://cdn.jsdelivr.net/gh/jerryzwj/jian-car@main/apk/jian-car-1.0.8.apk

## 界面

推荐页（顶部精选歌单横滑，下面无限推荐流）

![推荐页](shots/home.png)

播放中点一下封面，就在卡片里换成歌词（再点回到封面，不进全屏）

![卡片内嵌歌词](shots/inline-lyrics.png)

搜索（关键词会记住，重启后自动恢复；右侧「清空」一键重置）

![搜索](shots/search.png)

点开歌单（解析公开歌单后整张播放）

![歌单详情](shots/playlist.png)

超宽 / 低高度车机屏（1920×720，播放卡自动收封面，按钮不再被挤出）

![超宽屏自适应](shots/wide.png)

深色（默认）

![播放中](shots/playing.png)

浅色

![浅色主题](shots/light.png)

全屏歌词（当前行高亮、点击任意行跳转）

![歌词](shots/lyrics.png)

## 功能

- 三栏布局：左侧导航（推荐 / 搜索 / 收藏 / 设置）、中间列表、右侧常驻播放卡。整屏信息密度按 1920×1080 手点触控设计，列表行高 96dp，主按钮 68dp。
- 分辨率自适应：三栏宽度按屏宽百分比（导航 14%、播放卡 30%，各带上下限），播放卡封面按**可用高度**收敛（`min(卡宽, 卡高 − 268dp)`）。实测 1280×720、1024×600、1920×1080 全正常，21:9 的 1920×720（dp 1280×480）也不再溢出。
- 点封面看歌词：播放中点播放卡封面，就地切换成滚动歌词（当前行高亮、自动居中），再点回封面；底部「歌词」按钮仍进全屏歌词页。
- 搜索词保留：输入框内容实时存本地，切到别的页面再回来、或者杀掉 App 重启，都自动带着上次的关键词重搜一遍；右侧「清空」一键清空。
- 推荐页：`/api/v1/recommendations/home` 拿分类标签 + 歌单/专辑卡片，`/api/v1/recommendations` 拿单曲流。列表**滚到底自动加载**，用 `exclude` 累积已见 ID 去重；共享推荐源翻完后自动改用列表最后一首当种子走 `/recommendations/continue`，继续往下接。
- 歌单：点卡片进详情，`/api/v1/collections/resolve` 解析 Apple Music 歌单/专辑（`netease` 公开歌单同样可用），拿到整份曲目后「整张播放」或单曲点播。
- 队列续播：一首播完自动下一首，播到队列末尾不再停住，自动以当前歌为种子要 10 首续播候选追加进队列。
- 搜索：多平台聚合（当前源 + Apple Music / 网易云 / QQ 音乐 / B 站并发），去重后合并；单平台接口硬上限 20 条且不支持分页，所以列表本地分批每页 12 首、**下滑自动加载**（没有按钮）。实测搜 `love` 聚合出 79 首。
- 播放：ExoPlayer + Media3 `MediaSessionService`，后台播放、通知栏控制、断电续播（保存队列 + 进度）。
- 歌词：优先复用当前播放任务的 `/playbacks/{id}/lyrics`，失败再走 `/api/v1/lyrics`，再兜底 lrc.cx；支持逐行时间轴、自动滚动、点击跳转。
- 收藏 / 设置（音质 normal / hires、主题切换）本地持久化。
- 图标全部 Canvas 自绘，不依赖 emoji 字体，车机大屏上颜色、描边可控。
- 仪表歌词：把当前歌词行写进媒体标题，仪表/通知栏显示歌曲信息的位置即变成歌词位（默认开启，设置页可关）。
- 内置更新：设置页「检查更新 → 下载更新 → 安装」，启动 3 秒后静默检查，有新版在侧栏「设置」旁亮绿点。

## 状态栏 / 通知栏播放控制

媒体通知不是随手丢一个 `Notification` 就行，车机状态栏（DiLink）只认三件事同时满足的通知：**IMPORTANCE_DEFAULT 及以上的渠道 + 单色剪影 smallIcon + 真正的 MediaStyle**。media3 的默认实现三条都不占：渠道是 `IMPORTANCE_LOW`（只进通知抽屉，不占状态栏图标位），小图标用彩色启动图（车机渲染成空白），而且缺 `androidx.media` 时 `MediaStyle` 退化成普通样式。

所以这里做了三处修正：

1. `JianCarApp.onCreate` 里先自建渠道 `jian_car_media`，importance = DEFAULT、无声、无角标；系统渠道 importance 不可升级，若检测到旧渠道是 LOW 或带声音，先删再建。
2. `PlayerService` 用 `DefaultMediaNotificationProvider(this, {1001}, CHANNEL_ID, R.string.notif_channel_name).setSmallIcon(R.drawable.ic_stat_music)`，smallIcon 换成纯白音符剪影。
3. 依赖里加 `androidx.media:media:1.7.0`，media3 据此生成真正的 `MediaStyle` 通知，带 session token，系统才能把它识别成「媒体通知」而不是普通通知。

实测（Android 14 模拟器，`dumpsys notification`）：

```
NotificationRecord(pkg=com.jerryzwj.jiancar id=1001 importance=3
  channel=jian_car_media category=transport groupKey=media3_group_key actions=2 vis=PUBLIC)
isForeground=true foregroundId=1001 foregroundNoti=Notification(actions=2)
```

渠道 `mImportance=3`，通知常驻且带「上一首 / 暂停」两个动作，方控 NEXT 切歌后 metadata 与通知同步更新。

装到车机上如果仍然不显示，先看两处：中控「设置 - 应用 - 简·车乐 - 通知」是否被关掉；以及 DiLink 状态栏是否只在自带播放器前台时才显示媒体区（部分固件是这样，此时下拉通知抽屉里的媒体卡片仍然可用）。

## 内置更新怎么发版

App 启动或点「检查更新」时读仓库根的 `version.json`：

```json
{
  "versionCode": 6,
  "versionName": "1.0.5",
  "apk": "https://cdn.jsdelivr.net/gh/jerryzwj/jian-car@main/apk/jian-car-1.0.5.apk",
  "mirrors": ["https://fastly.jsdelivr.net/...", "https://cdn.statically.io/..."],
  "size": 9283289,
  "sha256": "ec74…",
  "notes": "更新说明"
}
```

发一版的流程：

1. 改 `android/app/build.gradle.kts` 的 `versionCode` / `versionName`，编译。
2. APK 复制到仓库 `apk/jian-car-<版本>.apk`。
3. 改 `version.json`（versionCode 必须严格大于上一版），把 APK 的 size / sha256 填准，`mirrors` 可留空。
4. `git push` 到 `jerryzwj/jian-car` 的 `main`。

检查更新走的是 **GitHub 内容 API**（`api.github.com/repos/.../contents/version.json`），它是动态接口、没有 CDN 缓存，推上去立刻生效；jsDelivr 有 12 小时边缘缓存（连 `?t=` 都绕不过），只作为兜底源。下载侧 `apk` + `mirrors` 依次回退，任一成功即停。

车机侧限制：第三方 App 拿不到静默安装权限，下载完只能拉起系统安装器，首次要点「允许安装未知应用」，之后每版点两下确认即可。

实测（Android 14 模拟器，1.0.4 → 1.0.5）：点「检查更新」→「发现新版本 v1.0.5」→「下载更新」→「下载完成」→「安装」→ 系统安装器弹「是否更新此应用」→ 装完版本号变 1.0.5。

## 仪表歌词（标题替换方案）

第三方 App 拿不到仪表写权限，但仪表、通知栏、车机媒体卡片、桌面音乐卡读的都是 MediaSession 的 `title`。所以这里把 `title` 直接写成当前歌词行，`artist` 写成「歌名 · 歌手」，封面、时长、进度都不动。

实现要点：

- 只在一行歌词切换时写一次（`replaceMediaItem` 换 metadata，不重新 prepare、不中断播放），不按 250ms 高频刷，避免车机端节流和闪烁。
- 优先用同进程的 ExoPlayer 直连，没有则退回 MediaController。
- 无歌词时自动回落到歌名；关掉开关立刻恢复歌名。

实测（模拟器，`dumpsys media_session`）：

```
[16] description=谁 (Live), 廖俊涛
[24] description=并没要求有谁能体会, 谁 (Live) · 廖俊涛
[32] description=反而让我流泪, 谁 (Live) · 廖俊涛
```

标题随播放逐行滚动，系统侧读到的就是歌词。实际是否出现在仪表上，取决于 DiLink 固件会不会镜像当前媒体信息；不显示的车型，这套 metadata 至少能让通知栏和下拉媒体卡片显示歌词。

## 方向盘切歌怎么生效

车机的方控本质是往当前 MediaSession 发媒体键，所以三路兜底，任一命中即可：

1. `MainActivity.onKeyDown` —— App 在前台时直接吃 `KEYCODE_MEDIA_NEXT/PREVIOUS/PLAY_PAUSE`。
2. `MediaSession.Callback.onMediaButtonEvent` —— 拿到原始媒体键 Intent，App 不在前台时也能响应。
3. `MediaSession.Callback.onPlayerCommandRequest` —— 车机媒体面板 / 通知走 `COMMAND_SEEK_TO_NEXT` 这类命令时兜底。

`Playback.next/prev/toggle` 内有 350ms / 300ms 防抖，避免同一次按键被两条路径各处理一次导致跳两首。

实测（Android 14 模拟器，同套 MediaSession 链路）：

- 前台按 NEXT → 切到下一首。
- 退到桌面再按 NEXT → 仍然切歌，`dumpsys media_session` 里 metadata 同步变化。
- 后台按 PLAY_PAUSE → `state=PAUSED(2)`。

海豹实车方向盘左侧的上一首/下一首/播放暂停，映射的正是这三个媒体键，装好即用，无需额外权限。

## 音源接口

| 用途 | 端点 |
| --- | --- |
| 搜索 | `GET /api/v1/search?platform=&q=&limit=` |
| 建播放任务 | `POST /api/v1/playbacks`（platform / query / selected_id / quality / include_cover） |
| 查任务 | `GET /api/v1/playbacks/{id}` → status / audio_url / format / duration |
| 歌词 | `GET /api/v1/playbacks/{id}/lyrics`、`GET /api/v1/lyrics` |
| 推荐 | `GET /api/v1/recommendations?platform=applemusic` |

必须遵守的几条：

- `audio_url` 带 `rev`，重新生成会变，**不能持久化**，旧 rev 请求返回 409。
- 任务不是永久凭证，404 就用 platform + id + query + quality 重建。
- 音频是单段 Range 增长的流，随机 seek 由 ExoPlayer 按 Range 补齐，进度条拖动做了 1 次 seek 收敛。
- `format` 字段可能与真实 `Content-Type` 不一致（Apple Music 无损常见 `audio/flac`），不要靠它判断解码方式。
- completed 的音频在媒体域 `music.zr.wiki`，必须用响应里的完整 URL，不自行换域名。

## 推荐 / 歌单 / 续播三个接口

一套「推荐 → 歌单 → 播完接着唱」的链路，全部走 `music.op.wiki`，都不需要账号：

| 用途 | 接口 | 说明 |
|---|---|---|
| 推荐首页 | `GET /api/v1/recommendations/home?platform=applemusic&limit=12` | 返回 `tags` / `playlists` / `tracks`；`playlists` 里的卡片混着专辑（`resource_type=albums`） |
| 单曲推荐流 | `GET /api/v1/recommendations?limit=30&exclude=id,id` | `exclude` 最多 500 个数字 ID，去重后返回新歌；`refresh=true` 让上游换一批 |
| 歌单解析 | `GET /api/v1/collections/resolve?platform=applemusic&url=...` | 只返回曲目元数据，不建任务、不存服务端；`netease` 支持公开歌单/专辑 |
| 队列续播 | `GET /api/v1/recommendations/continue?seed_id=...&exclude=...` | `source` 可能是 `applemusic-related` / `applemusic-personal` / `applemusic-autoplay` |

几个实测要点：

- 推荐是**服务端共享推荐源**，不是个人账号画像，所以池子有限：一路 `exclude` 到底会耗尽，代码里兜底改用「列表最后一首当种子」走 `continue`，池子才继续往下走。
- 没有账号级私人歌单接口，也没批量下载；歌单只能解析成曲目后逐首走 `search → playbacks` 流程。
- 推荐接口只支持 `applemusic`，音源切到网易云/QQ 时推荐页仍是 Apple Music 的池子。
- 这一组接口是 `Cache-Control: no-store`，别指望客户端缓存。

## 装到车上

1. 把 `简·车乐-1.0.8.apk` 拷到 U 盘（或直接在车机上用 App 内置更新），插到海豹中控的 USB 口。
2. 中控 → 文件管理 → 找到 APK → 安装；首次会提示"允许安装未知来源应用"，允许即可。
3. 打开「简·车乐」，首次启动给通知权限（否则通知栏控制不显示），之后进推荐页点歌即可。
4. 方向盘：左侧 ◀◀ / ▶▶ 切歌，中间键播放暂停。车机媒体卡片（下拉控制中心）里同样能控制。

卸载/升级直接覆盖安装，队列、收藏、主题都会保留。

## 构建

```powershell
$gradle="C:\Users\Administrator\.gradle\wrapper\dists\gradle-8.2.1-all\d8pvvlun5bx6sdtwqhf8y9z4b\gradle-8.2.1\bin\gradle.bat"
& $gradle -p "D:\code\jian-car\android" assembleRelease
```

产物：`app\build\outputs\apk\release\app-release.apk`。环境为 JDK 17 + SDK `D:\Android\Sdk`，依赖版本对齐手机版：Compose BOM 2024.02.00、Kotlin 1.9.22、AGP 8.2.1、Media3 1.4.1、OkHttp 4.12.0、Coil 2.5.0。

## 目录

```
app/src/main/java/com/jerryzwj/jiancar/
├── Models.kt       数据模型（Track / 搜索项）
├── OpApi.kt        op.wiki 接口封装（搜索 / 任务 / 歌词 / 推荐）
├── Store.kt        本地存储（队列、收藏、音质、主题、任务缓存）
├── Lyrics.kt       LRC 解析 + lrc.cx 兜底
├── Playback.kt     播放状态中心：队列、任务轮询、预取、歌词、仪表歌词推送
├── Update.kt       内置更新：内容 API 检查 / 多镜像下载 / 拉起安装器
├── PlayerService.kt MediaSessionService + 方控三路兜底
├── MainActivity.kt  入口、控制器绑定、前台按键
├── BootReceiver.kt  开机自启占位
└── ui/
    ├── Theme.kt     配色、深色渐变背景
    ├── Icons.kt     自绘图标（播放/暂停/上一首/下一首/心/词/播放指示）
    ├── CarApp.kt    三栏框架 + 推荐/搜索/收藏/设置
    └── NowPlaying.kt 播放卡 + 卡片内嵌歌词 + 全屏歌词
```

## 更新记录

- **1.0.8**：点封面就地显示歌词（再点回封面）；搜索词自动保存、切页面/重启后自动恢复并重搜，输入框加「清空」；播放卡按屏幕高度自适应，21:9 低高度屏不再溢出。
- **1.0.7**：推荐页精选歌单/专辑卡片（可整张播放）；列表下滑自动加载；队列播完自动续播。
- **1.0.6**：状态栏/通知栏媒体卡（MediaStyle + 自建渠道 + 单色剪影小图标）。
- **1.0.5**：内置更新（检查 / 多镜像下载 / 拉起安装器）。

## 已知限制

- 仪表歌词是「标题替换」的变通做法，不是真正的仪表写入；仪表是否渲染取决于 DiLink 固件。
- 状态栏媒体卡片由系统渲染，能控制播放/暂停/上一首/下一首，样式跟随车机固件；部分 DiLink 固件只在自带播放器前台时才在状态栏显示媒体区。
- 响度归一化（`/playbacks/{id}/loudness` 的 gain）尚未接入，不同平台曲目音量会有差异。
- 未做离线缓存与下载，断网后只能放已缓存在内存里的当前曲目。
- 歌词为逐行时间轴，未做逐字（TTML）。
- 推荐池只有 Apple Music，且是共享源：翻很多屏后会到底（此时显示「没有更多推荐了」），下次启动会重新从最新推荐开始。
- 歌单卡片来自 Apple Music 中文区首页，个性化程度取决于服务端配置，不代表个人口味。