<p align="center">
  <img src="docs/icon.svg" width="96" alt="OpenSwipe 图标">
</p>

<h1 align="center">OpenSwipe</h1>

<p align="center"><strong>把屏幕边缘变成你的手势面板。</strong></p>

<p align="center">开源 Android 边缘手势 · 无需 Root · 无广告 · 无追踪</p>

<p align="center">
  <a href="https://github.com/ARCJ137442/OpenSwipe/releases/latest"><img src="https://img.shields.io/github/v/release/ARCJ137442/OpenSwipe?style=for-the-badge" alt="最新 Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/ARCJ137442/OpenSwipe?style=for-the-badge" alt="MIT License"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.1">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
</p>

<p align="center">
  <a href="https://github.com/ARCJ137442/OpenSwipe/releases/latest">下载</a> ·
  <a href="docs/ROADMAP.md">路线图</a> ·
  <a href="docs/ARCHITECTURE.md">架构</a> ·
  <a href="docs/README.md">文档</a> ·
  <a href="docs/AI-USAGE.md">AI 使用披露</a>
</p>

<p align="center"><strong>简体中文</strong> | <a href="README-en.md">English</a></p>

> **1.3.0 已发布，可日常使用。** 1.4.0 正在把触发模型统一为「点击 / 按住 / 轻推 / 滑动 → 距离片 → 动作束」；状态见 [路线图](docs/ROADMAP.md)。

## 它是什么

OpenSwipe 是一个开源的 Android 边缘手势应用。它把左、右、底三条屏幕边缘变成可配置的触发区：从边缘向内滑动或轻推，就能执行返回、回主页、打开应用、发送通知，甚至请求你自己的 HTTP 接口。

不需要 Root，不需要电脑，也不绑定特定桌面；不同 ROM 的后台与输入法行为仍有差异。

## 为什么是 OpenSwipe

- **三条边都能用**：左、右、底独立启用、独立设触发厚度，不是只做一个「返回」。
- **动作真的可以 DIY**：每个分区可以绑定系统动作、启动应用、HTTP 请求或本地通知；常用方案有预设，细节可以逐项改。
- **出问题能看见**：内置开发者可视化、运行日志和自检，边缘没反应时可以判断是「没收到触摸」「判定没命中」还是「动作失败」。
- **默认克制**：无广告、无追踪；不联网也能用，只有你显式配置的 HTTP 动作会访问你指定的地址。

## 工作方式

```text
左 / 右 / 底边缘
      ↓
触发带 + 起点分区
      ↓
滑动 / 轻推
      ↓
返回、主页、最近任务、启动应用、HTTP、通知……
      ↓
没有命中 → 点按回放；滑动不回放（可配置）
```

OpenSwipe 用 Android 无障碍服务创建边缘传感带，并在抬手时结算动作；默认只回放点按，未命中的滑动不再重放一遍。回放是尽力重建，不是系统级透传，边界见[已知限制](KNOWN-LIMITATIONS.md)。

## 功能

| 能力 | 说明 |
|---|---|
| **三边触发** | 左、右、底独立开关与触发厚度；可按边调整，避开输入法边缘按键 |
| **分区** | 每条边多个起点分区，每区独立动作、颜色和启用状态 |
| **手势** | 向内滑动或轻推；短滑与长滑可绑定不同动作 |
| **系统动作** | 返回、主页、最近任务、锁屏、截屏、分屏、媒体控制、音量等 |
| **自定义动作** | HTTP 请求（方法 / URL / 头 / 体 / 超时）与本地通知，按分区绑定 |
| **预设与编辑** | iOS / Android / 媒体预设，地图定位、草稿编辑、无副作用试滑 |
| **反馈** | 跟手贝塞尔拉伸、分区颜色、提示音与振动 |
| **诊断** | 开发者可视化、实时运行日志、自检注入；应用内也保持手势 |
| **后台** | 可选「在最近任务中隐藏」；服务仍受系统后台策略影响 |
| **未命中回放** | 默认只回放点按；滑动未命中/回撤不回放，可切到总是/从不 |

## 快速开始

1. 从 [Releases](https://github.com/ARCJ137442/OpenSwipe/releases/latest) 下载最新 APK。Debug 签名包可直接安装；未签名 release 包需要自行签名。
2. 安装到 Android 8.0（API 26）或更高版本的设备。
3. 打开 OpenSwipe，按权限引导启用无障碍服务。
4. 点任意一条边进入设置，选择分区动作；回到桌面，从边缘向内滑动或轻推。

> 如果右边缘的触发带覆盖了输入法最右侧按键，可把该边的触发宽度调窄；说明见[已知限制](KNOWN-LIMITATIONS.md)。

## 隐私与权限

- **无广告、无追踪、无分析**：没有 AdMob、Firebase Analytics 或 Crashlytics。
- **默认不联网**：`INTERNET` 权限只服务你显式配置并触发的 HTTP 动作；没有后台轮询、遥测或自动重试。
- **无障碍权限用于手势**：创建边缘传感带、执行系统动作，并检测前台窗口切换以取消在途手势；不记录输入内容或界面文字。
- **日志留在本机**：诊断日志写入应用私有目录，不包含输入内容、界面文字或机型；HTTP 请求头、正文和响应不落日志。
- **备份关闭**：`allowBackup=false`，避免请求头里的凭据被系统备份带走。

## 已知限制

- 条带内的非手势触摸默认只回放点按；滑动未命中/回撤默认不回放，输入法边缘按键仍会回放。可在设置中切到总是回放或从不回放；回放不等同 Android 原生透传，快速连点等场景可能有延迟或偶发丢失。
- 系统导航、厂商 ROM 的后台限制和输入法行为会因设备而异；本项目提供诊断工具，但不能保证所有 ROM 上完全一致。
- 当前版本还没有动作束与任意距离片，分区数量也有临时上限；1.4.0 会按[路线图](docs/ROADMAP.md) R1–R5 统一触发模型并移除固定枚举上限。

完整边界、取证方法与排查入口见 [KNOWN-LIMITATIONS.md](KNOWN-LIMITATIONS.md)。

## 文档

| 文档 | 内容 |
|---|---|
| [路线图](docs/ROADMAP.md) | 1.3.0 已交付内容、1.4.0 计划与后续候选 |
| [架构](docs/ARCHITECTURE.md) | 运行时链路、关键不变量、目录职责 |
| [手势模型契约](docs/plan/GESTURE-TRIGGER-MODEL.md) | 1.4.0 的触发/距离片/动作束设计 |
| [已知限制](KNOWN-LIMITATIONS.md) | 回放、输入法、后台恢复与配置边界 |
| [更新日志](CHANGELOG.md) | 每个版本的实际变化 |
| [贡献指南](CONTRIBUTING.md) | 版本、提交、分支、设计默认值与 AI 披露规则 |
| [AI 使用披露](docs/AI-USAGE.md) | AI 参与的时间、角色、模型与披露口径 |

## 从源码构建

需要 JDK 21 与 Android SDK 35：

```bash
git clone https://github.com/ARCJ137442/OpenSwipe.git
cd OpenSwipe
./gradlew :app:testDebugUnitTest :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

发布构建会生成未签名包：

```bash
./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release-unsigned.apk
```

## AI 使用披露

本项目在开发中使用 AI 辅助。参与模型、角色与时间范围见 [docs/AI-USAGE.md](docs/AI-USAGE.md)；最终设计决策、验收与发布由维护者负责。披露不改变 MIT 许可。

## License

[MIT](LICENSE)

---

<p align="center"><sub>人人可 DIY 的手势导航 · 开源拯救世界</sub></p>
