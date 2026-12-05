package com.openswipe.ui.util

import com.openswipe.model.ActionNode

fun actionCategories(actions: List<ActionNode> = ActionNode.allFixed()): List<Pair<String, List<ActionNode>>> {
    val grouped = actions.groupBy { action ->
        when (action) {
            ActionNode.Back, ActionNode.Home, ActionNode.Recents, ActionNode.SwitchLastApp,
            ActionNode.SplitScreen, ActionNode.NoAction -> "系统导航"
            ActionNode.Setting, ActionNode.PowerSummary, ActionNode.DateTimeSettings,
            ActionNode.LockScreen, ActionNode.Screenshot, ActionNode.PowerMenu, ActionNode.ToggleFlashlight -> "系统设置"
            ActionNode.NotificationPanel, ActionNode.QuickSettings -> "面板"
            ActionNode.MediaPlayPause, ActionNode.MediaNext, ActionNode.MediaPrevious,
            ActionNode.VolumeUp, ActionNode.VolumeDown -> "媒体"
            ActionNode.Browser, ActionNode.Dialer, ActionNode.VoiceCommand, is ActionNode.LaunchApp -> "应用"
            is ActionNode.HttpAction, is ActionNode.Notify -> "自定义"
        }
    }
    return listOf("系统导航", "系统设置", "面板", "媒体", "应用").map { it to grouped[it].orEmpty() }
}
