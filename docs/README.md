# OpenSwipe 文档索引

当前发布：**1.3.0**（2026-12-05）。下一开发线：`1.4.0`，计划见 [ROADMAP.md](ROADMAP.md)。

## 先读哪一篇

| 你是 | 从这里开始 |
|---|---|
| 第一次安装/使用 | [项目 README](../README.md) |
| 接手代码、准备改功能 | [CLAUDE.md](../CLAUDE.md) → [ARCHITECTURE.md](ARCHITECTURE.md) |
| 想知道接下来做什么 | [ROADMAP.md](ROADMAP.md) |
| 改手势判定/配置格式 | [plan/GESTURE-TRIGGER-MODEL.md](plan/GESTURE-TRIGGER-MODEL.md) → [ARCHITECTURE.md](ARCHITECTURE.md) |
| 排查边缘失效、输入法冲突 | [KNOWN-LIMITATIONS.md](../KNOWN-LIMITATIONS.md) → 应用内诊断日志 |
| 想查版本变更 | [CHANGELOG.md](../CHANGELOG.md) |
| 想了解 AI 参与范围 | [AI-USAGE.md](AI-USAGE.md) |
| 找早期设计背景 | [archive/README.md](archive/README.md) |

## 文档职责

- **README**：对外功能、安装、隐私与最短构建步骤。
- **ARCHITECTURE**：当前运行时链路、关键不变量、目录职责。
- **ROADMAP**：唯一的需求/状态清单；完成项与后续项都在这里更新。
- **plan/GESTURE-TRIGGER-MODEL**：下一版手势引擎的语义契约与迁移边界，尚未实现。
- **KNOWN-LIMITATIONS**：当前版本真实做不到或只能尽力而为的事。
- **CHANGELOG**：已经随版本交付的变化，不写未来计划。
- **CONTRIBUTING**：版本、提交、分支、设计默认值与 AI 披露规则。
- **AI-USAGE**：AI 参与的时间、角色、模型、各 Harness 的自证方法与披露规范。
- **archive/**：历史材料，只用于追溯，不作为当前事实。

同一件事只在一个地方维护：功能状态进 ROADMAP，已交付历史进 CHANGELOG，当前行为进 ARCHITECTURE，边界进 KNOWN-LIMITATIONS。
