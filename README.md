# <img src="docs/icon.svg" width="48" align="center"/> OpenSwipe

**开源安卓手势导航** — 通过无障碍权限（AccessibilityService）实现自定义手势导航，无需 Root。

无广告 · 无追踪 · 完全开源 · 永久免费

[English](README-en.md) | **中文**

[文档](docs/README.md) · [路线图](docs/ROADMAP.md) · [架构](docs/ARCHITECTURE.md) · [已知限制](KNOWN-LIMITATIONS.md) · [AI 使用披露](docs/AI-USAGE.md)

---

### 功能

| 分类 | 功能 | 状态 |
|------|------|------|
| **手势引擎** | 分区手势引擎（触发分区 → 动作；滑动/轻推、每区独立绑定） | ✅ |
| **分区控制** | 每个分区独立启用/禁用、动作与反馈色 | ✅ |
| **触发模式** | 分区独立选择滑动或轻推；轻推方向可选仅向内、兼容旧版的任意方向 | ✅ |
| **配置持久化** | DataStore；当前格式 v3，读取失败安全回退 | ✅ |
| **预设方案** | 内置预设（iOS 风格 / Android 经典 / 媒体控制） | ✅ |
| **三边分区** | 每条边分区可配；1.3.0 暂限左右 4 / 底部 3，1.4.0 移除固定上限 | ✅ |
| **系统动作** | 返回/主页/最近任务、锁屏、截屏、分屏、媒体与音量等 | ✅ |
| **自定义动作** | HTTP 请求（方法/URL/头/体/超时/重定向）与本地通知，按分区绑定 | ✅ |
| **边缘配置** | 每条边独立的触发宽度/高度 | ✅ |
| **地图与试滑** | 点地图定位分区，编辑与试滑不改变存档，应用后生效 | ✅ |
| **开发者可视化** | 实时触发带、触摸点轨迹、判定与状态 HUD；全部非触摸窗口 | ✅ |
| **运行日志** | 内存/文件双份、实时刷新、行数/大小统计、复制界面或文件尾 | ✅ |
| **后台隐藏** | 最近任务不显示 OpenSwipe，服务仍常驻；可关闭 | ✅ |
| **现代 UI** | Jetpack Compose Material3 | ✅ |
| **品牌标识** | 品牌矢量图标 | ✅ |

默认触发带为左右 **20dp**、底部 **10dp**：左右按 1.1.0 基线与手指起手习惯保留较宽，底部压到输入法按键之下。每条边可在自己的设置页覆盖触发宽度/高度。窗口按系统栏内缩（与 1.1.0 一致），不会整条落进系统手势区。右边缘 20dp 可能覆盖输入法最右侧按键（如 p）的一部分；若点按 p 时有时无，把右边缘调到 10dp，让该区域原生交给输入法。条带内的非手势输入采用尽力回放，不等同 Android 原生透传。详情、取证与诊断日志入口见 [已知限制](KNOWN-LIMITATIONS.md)。

### 🛡️ 隐私承诺

- ❌ **零广告** — 没有 AdMob、AppLovin、Facebook Ads
- ❌ **零追踪** — 没有 Firebase Analytics、Crashlytics
- ⚠️ **默认不联网** — 只有你配置并触发的 HTTP 动作会向指定 URL 发送请求；无后台轮询、无分析
- ✅ **完全开源** — 每一行代码都可审计

### 🤖 AI 使用披露

本项目使用 AI 辅助开发。模型、角色与时间范围见 [docs/AI-USAGE.md](docs/AI-USAGE.md)；最终设计决策、验收与发布由维护者负责。

### 📱 安装

1. 从 [Releases](https://github.com/ARCJ137442/OpenSwipe/releases) 下载 APK
2. 安装到手机
3. 打开 App → 跟随权限引导开启无障碍服务
4. 从屏幕边缘滑动，开始使用！

### 🔧 技术架构

```
com.openswipe/
├── service/     → AccessibilityService + 保活 + 开机自启
├── overlay/     → TYPE_ACCESSIBILITY_OVERLAY 窗口管理
├── gesture/     → 边缘检测、判定、触摸回放
├── rule/        → 旧规则图（仅迁移/兼容）
├── action/      → 系统动作 + 用户自定义 HTTP/通知动作
├── diag/        → 运行日志与诊断
├── feedback/    → 贝塞尔曲线拉伸 + 振动反馈
└── ui/          → Jetpack Compose Material3
```

**技术栈**: Kotlin 2.1 · Jetpack Compose · Material3 · DataStore · Coroutines

**核心原理**:
```kotlin
// 通过无障碍服务执行系统级操作，无需 Root
performGlobalAction(GLOBAL_ACTION_BACK)     // 返回
performGlobalAction(GLOBAL_ACTION_HOME)     // 主页
performGlobalAction(GLOBAL_ACTION_RECENTS)  // 最近任务
```

### 🏗️ 构建

```bash
git clone https://github.com/ARCJ137442/OpenSwipe.git
cd OpenSwipe
./gradlew assembleDebug
# APK 输出: app/build/outputs/apk/debug/app-debug.apk
```

要求: Android Studio 2024.2+ · JDK 21 · Android SDK 35

### 📋 路线图

当前版本 **1.3.0**（2026-12-05 发布）。后续计划与状态只在 [docs/ROADMAP.md](docs/ROADMAP.md) 维护。

### 📄 许可证

[MIT](LICENSE)

---

> 最后更新: 2026-12-05

> ✨ *人人可DIY的手势导航 — 开源拯救世界* 🚀
