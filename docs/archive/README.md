# 历史文档归档

这里的文件记录 OpenSwipe 早期阶段的设计、排障和研究，**不代表当前实现**。保留它们是为了追溯当时的判断，不用于指导新改动。

当前入口：

- [项目 README](../README.md)
- [当前架构](../ARCHITECTURE.md)
- [路线图](../ROADMAP.md)
- [当前手势模型契约](../plan/GESTURE-TRIGGER-MODEL.md)
- [已知限制](../../KNOWN-LIMITATIONS.md)

| 文件 | 历史用途 | 为什么归档 |
|---|---|---|
| `PLAN.md` | Issue #4：左右/底部开关与 DataStore 实时生效 | 已由当前 `EdgeConfig` + DataStore 流程取代 |
| `PLAN-bottom.md` | 底部 20–80dp、默认 48dp、轻触/滑动切换 | 当前默认左右 20dp、底部 10dp，按边独立设置 |
| `PLAN-bugfix.md` | 早期阻尼 5.0 / 阈值 15 的滑动异常分析 | 阈值与实现均已变化 |
| `bipartite-graph-model.md` | 二部图规则引擎设计 | 当前 UI 以分区 + 触发方式组织；`rule/` 仅保留迁移/兼容 |
| `fix-keepalive.md` | 杀后台后服务恢复的竞态分析 | 相关修复已进入 1.3.0 |
| `fix-rule-conflict.md` | 旧规则图与 `GestureConfig` 双配置冲突 | 当前以 v3 边缘配置为唯一写入源 |
| `reference implementation-keepalive-study.md` | reference implementation 保活策略研究 | 研究参考，不是当前实现契约 |
| `oss-audit-report.md` | MIT 合规审核（当时 LICENSE 缺失） | LICENSE 已存在，审核结论已过期 |

归档文档中的代码路径、阈值和“待实现”状态都可能与当前代码不符；需要事实时以源码、[ARCHITECTURE.md](../ARCHITECTURE.md) 和 [KNOWN-LIMITATIONS.md](../../KNOWN-LIMITATIONS.md) 为准。
