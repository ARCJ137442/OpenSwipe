# OpenSwipe 架构

状态：1.3.0（2026-12-05）。本文描述**当前实现**；1.4.0 的目标模型见 [plan/GESTURE-TRIGGER-MODEL.md](plan/GESTURE-TRIGGER-MODEL.md)。

## 1. 运行时链路

```
AccessibilityService
  └─ GestureEngine                配置流、会话所有权、反馈/调试窗
      ├─ OverlayManager           传感器、反馈、调试窗口
      │   └─ EdgeGestureDetector  单边触摸流、起点分区绑定
      │       └─ PartitionSession 位移/时长 → 动作或回放
      ├─ TouchRelay               让路两帧后注入点击/轨迹
      └─ ActionDispatcher         系统动作、HTTP、通知
```

- **服务**：`GestureAccessibilityService` 在 `onServiceConnected` 恢复已保存配置；窗口变化、息屏、服务中断都会取消在途会话。
- **传感器**：每条边的活跃区段创建一个 `TYPE_ACCESSIBILITY_OVERLAY` 窗口；相邻活跃分区合并为一个 span，非活跃区段不接管。
- **判定**：DOWN 绑定起点分区，整段会话使用该分区；移动越过 slop 后按方向/距离判定；未命中、无动作或取消后按 `ReplayPolicy` 决定是否回放。
- **回放**：默认 `TAPS_ONLY`：点按回放，滑动未命中/回撤吞掉；可切到 `ALWAYS` 或 `NEVER`。需要回放时，手指抬起后传感器短暂 `FLAG_NOT_TOUCHABLE`，等两帧让窗口事务生效，再用 `dispatchGesture` 注入；点击固定 10 ms，拖动按原始时长。
- **动作**：系统动作经无障碍 API；HTTP 在 IO 线程执行；通知走系统通道。动作失败只影响该动作。

## 2. 配置与状态

- 唯一持久化入口：DataStore `settings`；边缘配置以 JSON 字符串保存。
- 当前配置格式：**v3**；`EdgeConfigJson` 可读 v2/v3。读取失败进入 `configReadError`，使用默认值但**不覆盖**原数据。
- `OpenSwipeApp.gestureConfigFlow` 把偏好快照映射为 `GestureConfig`；配置变化会先取消在途会话，再按当前边配置重算传感窗。**当前实现的 `Sensor` 身份仍包含整份 `EdgeConfig`，所以动作/颜色变化也可能触发窗口重建**；1.4.0 R6 计划把窗口身份收窄到捕获几何。
- 旧 `rule/` 规则图仅保留迁移/兼容，不再是新 UI 的写入源。
- 配置中的默认值集中在 `GestureDefaults` / `TriggerGeometry`；用户可恢复默认，但安全边界（HTTP 协议/超时/体积、TLS 校验）不开放绕过。

## 3. 关键不变量（改代码前先核对）

1. **不检查 `FLAG_IS_ACCESSIBILITY_EVENT (0x800)`**。它不是自注入专属标记，真实触摸也会携带；检查它会让所有边缘手势变成 `IGNORED`。防递归只靠窗口让路 + 在途队列。
2. **传感器使用 1.1.0 的窗口形态**：类型 2032、flags 808、系统栏默认内缩；不要对传感器调用 `setFitInsetsTypes(0)`，否则触发带会落进系统手势区。
3. **分区用屏幕原始坐标绑定**，不能用窗口局部坐标；传感器会被系统栏内缩。
4. **回放前等两帧**。`updateViewLayout` 是服务端事务，一帧不保证 `FLAG_NOT_TOUCHABLE` 已生效；否则注入的 DOWN 会打回自己的传感器。
5. **点击回放时长 10 ms**。`StrokeDescription` 要求时长 > 0；起点/终点必被采样。不要改回 `getTapTimeout()` 作为接触时长。
6. **一次会话只结算一次**；指针变化、CANCEL、切窗、息屏、配置语义变化都丢弃，不重试已接受的注入。
7. **隐私**：不记录输入内容、界面文字、机型/厂商；HTTP 请求头/正文/响应不落日志；只有用户配置的 HTTP 动作联网。
8. **不新增固定枚举上限**。分区/路由/动作/距离片的数量只受客观限制（至少 1px 沿边宽度、连续 span 合并后的窗口数、线性配置/绘制成本）；默认值服务日常，高级数量走「自定义」，见 [ROADMAP.md](ROADMAP.md) R5。

## 4. 目录职责

```
com.openswipe/
├── service/     AccessibilityService、保活、前台窗口、自检
├── overlay/     传感器/反馈/调试窗口与 Edge 几何
├── gesture/     检测器、分区会话、回放队列、手势配置
├── action/      系统动作、HTTP、通知、动作结果
├── diag/        内存/文件运行日志与诊断报告
├── feedback/    贝塞尔拉伸、振动/提示音
├── rule/        旧规则图（迁移/兼容）
├── model/       EdgeConfig、ActionNode、默认值、JSON 编解码
└── ui/          Compose 设置/边编辑/试滑/诊断
```

## 5. 当前版本的边界

- 1.3.0 的分区编辑器仍限左右各 4、底部 3；每个分区只有主/次两个滑动动作，没有 TAP/HOLD/任意距离片。这是**当前实现边界，不是技术上限**；1.4.0 按 [ROADMAP.md](ROADMAP.md) R1–R5 改造。
- 回放是尽力重建，不是原生透传；压力、尺寸、source、历史采样无法还原。条带内的按键点击可能延迟或被下一次触摸取消；把该边触发宽度调窄可让按键原生通过。
- 详细诊断日志当前常开；1.4.0 计划增加默认关闭的总开关（R4）。

## 6. 诊断与验收

- 应用内：设置 → 诊断 → 查看/复制运行日志、开发者可视化、自检注入。
- 日志：内存 2000 行 + `files/diag.log`（2 MB 轮转）；不含输入内容/机型。
- 本地验收：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；发布前再跑 `:app:assembleRelease` 与 lintVital。
- 真机验收重点：边缘滑动是否命中、条带内按键是否原生/回放、锁屏与切窗后是否恢复、通知/HTTP 动作是否按预期执行。
