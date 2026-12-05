package com.openswipe.model

import java.util.UUID

enum class TriggerMode {
    /** 轻推模式，越过系统触摸阈值后松手执行主动作；方向由分区配置决定。 */
    TOUCH,
    /** 向内滑动越过阈值后，松手执行匹配动作。 */
    SWIPE,
}

data class GestureRule(
    val id: String = UUID.randomUUID().toString(),
    val trigger: TriggerNode,
    val action: ActionNode,
    val enabled: Boolean = true,
    val triggerMode: TriggerMode = TriggerMode.SWIPE,
)
