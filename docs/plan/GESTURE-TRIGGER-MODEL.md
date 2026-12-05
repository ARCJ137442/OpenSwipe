# 手势触发模型 v2（设计契约）

状态：**提案，未实现**。目标是先把语义、默认值和迁移定清楚，再改引擎；不改变当前已修复的触摸接收/回放行为。

## 1. 第一性原理

一次触摸流可以被连续分类：

```
起点（哪条边 + 沿边哪个分区）
  → 触发方式（点击 / 按住 / 划动）
  → 方向（向内 / 沿边上 / 沿边下）
  → 距离区间（阻尼后 px，任意段）
  → 动作束（有序多个动作）
```

分区只是**起点分类**；现有的「短划/长划」只是距离轴上的两个默认区间。方向与按住时长是同一模型上的另外两个轴，不应再作为特例字段堆叠。

## 2. 数据模型（建议）

```kotlin
enum class TriggerKind { TAP, HOLD, SWIPE }
enum class SwipeDirection { INWARD, TANGENTIAL_UP, TANGENTIAL_DOWN }
enum class ActionMode { SEQUENTIAL, CONCURRENT }

data class TriggerRoute(
    val kind: TriggerKind,
    val direction: SwipeDirection = SwipeDirection.INWARD, // 仅 SWIPE 使用
    val minDistancePx: Float = 0f,        // 阻尼后；TAP/HOLD 忽略
    val maxDistancePx: Float? = null,     // null = 无穷
    val minHoldMs: Long = 0,               // 仅 HOLD 使用
    val maxHoldMs: Long? = null,
    val actions: List<ActionNode>,         // 空 = 无动作 → 回放
    val actionMode: ActionMode = ActionMode.SEQUENTIAL,
    val color: Int? = null,                // 反馈色；null 用分区色
    val label: String = "",                // 悬浮说明文本
    val enabled: Boolean = true,
)

data class PartitionConfig(
    ...,
    val routes: List<TriggerRoute>? = null, // null = 由旧字段派生
)
```

旧字段 `primary/secondary/triggerMode/touchDirection/secondaryDistancePx` 保留为**兼容投影**；读取时若 `routes == null`，按第 4 节生成默认路由。写入新配置时升级到 v4，旧版读取 v4 进入安全失败（不覆盖数据）。

## 3. 判定顺序（必须确定）

1. DOWN 绑定起点分区（现有行为）。
2. 指针变化/CANCEL/切窗/息屏：丢弃（现有行为）。
3. UP 时按以下顺序选路由：
   - 位移 ≤ slop 且时长 < 最短 HOLD 门槛 → **TAP** 路由；
   - 时长达到 HOLD 区间 → **HOLD** 路由（默认在 UP 结算，见开放决策）；
   - 位移 > slop → **SWIPE** 路由：先按方向分类，再按阻尼后距离落入 `[min,max)` 区间。
4. 多条命中：方向精确优先于 INWARD；距离区间更窄优先；再按列表顺序稳定选择。
5. 无命中、无动作或方向不接受 → **Replay**（交给下层），绝不吞掉。
6. 沿边划动只有在存在启用的 TANGENTIAL 路由时才被接管；否则一律 Replay（滚动不被抢）。

## 4. 默认值（保持现有手感）

每个分区默认生成两条 SWIPE INWARD 路由：

- `[minSwipeThreshold, secondaryDistance)` → `primary`
- `[secondaryDistance, ∞)` → `secondary`（若 `secondary == NoAction` 则不生成）

TAP 默认无路由 → 回放；HOLD 默认无路由；TANGENTIAL 默认关闭。默认仍是最多 2 段，但路由数量不设上限（用户可加任意段）。

`TOUCH`（轻推）投影为一条 SWIPE INWARD 路由：`[slop, secondaryDistance)` → primary；`ANY_DIRECTION` 轻推仅在无方向冲突时保留兼容（需在实现时明确优先级，避免抢滚动）。

## 5. 多动作

`actions` 是有序列表；两种模式：

- `SEQUENTIAL`（默认）：按顺序执行，等待每个动作完成；失败记录并继续后续（可在开放决策中改为中止）。
- `CONCURRENT`：按顺序启动，不等待；用于 HTTP、通知等可并行动作。

系统全局动作（Back/Home/Recents）建议 SEQUENTIAL；HTTP/通知可 CONCURRENT。动作束在 **UP 结算后** 执行，不在 MOVE 热路径触发；取消/切窗后不得启动。

## 6. 反馈

- 颜色取自命中路由（无则分区色）；距离跨段时颜色切换，但必须同时显示文字/图标，不能只靠颜色。
- 悬浮说明文本显示命中动作名（或用户自定义 `label`）；试滑画布复用同一路由选择器。
- 反馈只读取已预计算的路由表；不在绘制帧解析配置。

## 7. 性能契约

- **配置变化时**：解析/校验/编译路由表（不可变 List），预计算区间边界；重建传感器窗口。
- **每个 MOVE**：只做方向/距离比较与命中路由选择；不分配对象、不写日志、不做 IO。
- **UP**：结算一次，启动动作束；HTTP/通知在 IO 作用域。
- **HOLD**：每个手势最多一个计时器；达到区间边界可在 UI 上提示，动作是否提前触发由开放决策决定。
- 开发者可视化关闭时零额外回调；开启时也只更新一个非触摸画布。

## 8. 迁移与兼容

- v3 → v4：把 primary/secondary/triggerMode/touchDirection 编译为默认路由；原字段保留用于旧版读取。
- v4 读取：`routes` 优先；缺失时回退旧字段。
- 旧版读 v4：安全失败（readError，不覆盖原数据）；文档写明。
- 迁移测试：每个分区默认路由等价于当前短/长滑；TOUCH 等价；NoAction 仍回放。

## 9. 开放决策

- **D1 HOLD 时机**：UP 后按总时长结算（推荐，最不意外） vs 达到阈值立即触发（更像长按菜单）。建议默认前者，路由可选 `fireAtThreshold`。
- **D2 多动作失败**：失败后继续（推荐，最大化“尽可能触发”） vs 中止后续。
- **D3 切向子带**：默认关闭；开启时建议只识别外侧 8dp 且要求更大距离，降低抢滚动。
- **D4 动作束 UI**：先做列表（添加/排序/删除），不做矩阵；路由多时折叠。

以上四项确认后，按「模型 → 编译/迁移 → 判定 → 动作束 → 反馈 → 编辑器」实施。
