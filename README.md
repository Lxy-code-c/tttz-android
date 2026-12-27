# 天天跳绳 · 离线版（Android）

把「天天跳绳」单文件网页版封成安卓 App：**摄像头体感自动数数，全程离线**。手机往支架上一立、对着全身，跳一下记一下；没有摄像头权限也能用「手动点按」模式。

- 安装包：[Releases · v1.2.0](https://github.com/Lxy-code-c/tttz-android/releases/latest)（下载 `tttz-1.2.0.apk`，约 141 KB；仓库根目录也放了一份）
- 系统要求：Android 7.0（API 24）及以上，竖屏
- 联网：**不联网**。代码里没有任何网络请求，装完拔网线照样用

| 首页 | 50 款趣运动（可分类筛） | 玩起来 |
|---|---|---|
| ![首页](docs/home.png) | ![趣运动面板](docs/panel.png) | ![攀岩](docs/game_climb.png) |

## 功能

| 模块 | 说明 |
|---|---|
| 摄像头识别 | 纯前端帧差算法（行剖面位移积分），不用装任何模型，跳一下记一次，语音报数 |
| 手动兜底 | 没授权摄像头 / 光太暗，切「手动点按」，跳一下点一下屏幕 |
| 计时跳 | 30 秒 / 1 分钟 / 2 分钟 / 3 分钟，到点自动结算 |
| 追高训练 | 3 组×100 / 5 组×150 / 6 组×200，跳完自动歇，附身高记录与曲线 |
| 间歇 HIIT | 跳-歇循环，轮数、时长可调 |
| 亲子对战 | 两人轮流各跳一段时间，自动比胜负 |
| 趣运动 | **50 款**小游戏，按接 / 打 / 节奏 / 躲 / 射 / 攀 / 守 / 格 / 力九类分类筛选（接礼物、躲汽车、点球大战、投飞镖、保龄球、九宫格亮灯、拔河、攀岩……），30/60/90 秒，跳一下就是一次游戏输入 |
| 成绩与激励 | 每日目标环、连续打卡、10 个成就、近 7 天柱状图、个人最佳、卡路里估算 |
| 数据 | 本地保存最近 200 条记录，可导出/导入 JSON 备份（换手机不丢） |

## 安装

1. 手机浏览器或电脑下载 `tttz-1.2.0.apk`，传到手机；
2. 点开安装，系统提示「未知来源」时允许一次；
3. 首次进入会请求**摄像头**权限，允许后才能自动数数（拒绝也能用手动模式）。

## 校验

```text
文件: tttz-1.2.0.apk   大小: 144224 字节
SHA-256: d8c378b978fc396c7ac4f8e18490ac5bc9be022aed4c8bb0753622510aaba4c4
签名: APK Signature Scheme v2 + v3（minSdk 24 无需 v1）
```

## 权限说明

| 权限 | 用途 |
|---|---|
| `CAMERA` | 体感识别跳绳，画面只在手机本地处理，不上传 |
| `VIBRATE` | 计数时的轻微震动反馈 |
| `INTERNET` | 仅用于 WebView 加载 APK 内部的本地页面（`https://appassets.androidplatform.net/` 由本 App 自己拦截返回），**没有任何外发请求** |

## 实现要点

- 页面不是 `file://`，而是用 `WebViewClient.shouldInterceptRequest` 把 `https://appassets.androidplatform.net/` 映射到 APK 内 `assets/`。这样页面处在**安全上下文**里，`getUserMedia`（摄像头）才能用——`file://` 下会被浏览器直接禁掉。
- 页面加载失败（个别机型拦截不生效）时自动退回 `file:///android_asset/index.html` 兼容模式，手动点按照常可用。
- WebView 没有 `speechSynthesis`，语音报数改走原生 `TextToSpeech`（`NativeTTS` 桥），网页版仍走浏览器语音。
- 返回键：跑动中先暂停；有弹层先关弹层；连按两次才退出，避免手滑丢一局。
- 切到后台自动暂停，屏幕常亮（`FLAG_KEEP_SCREEN_ON`），跳绳时不会黑屏断识别。

## 自己构建

不需要 Gradle，用 Android SDK 的 build-tools 直接出包（`build.sh` 已写好整套流水线）：

```bash
export ANDROID_HOME=/path/to/android-sdk      # 需 platforms;android-34 + build-tools;34.0.0
export JAVA_HOME=/path/to/jdk17               # sdkmanager/d8 需要 JDK 17
bash build.sh                                  # 产出 tttz-1.0.0.apk
```

流程：`aapt2 compile` → `aapt2 link`（带 assets）→ `javac --release 8` → `d8` → 打包 `classes.dex` → `zipalign` → `apksigner`。

## 已知限制

- 体感算法在**低帧率（<15fps）、目标过小（人占画面不到 1/6）、跳得极慢极矮**这几种情况下会漏计；页面里已有「帧率偏低」提示，建议退到 1.5–2 米、背景干净、别逆光。
- 识别不需要联网也不需要上传，但**光线**和**机位**决定效果，这是纯前端帧差方案的物理上限。
- 本仓库的 APK 由 Linux 云主机构建，已通过签名校验、清单/资源/dex/assets 完整性检查；**未在真机上做完整回归**，装机后遇到机型问题请开 Issue 附机型与现象。

## 许可

MIT
