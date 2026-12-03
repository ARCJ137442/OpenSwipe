package com.openswipe.model

import java.util.UUID

enum class TriggerMode {
    /** 接触跟踪兼容模式，移动后松手才执行主动作。 */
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
