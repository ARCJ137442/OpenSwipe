package com.openswipe.action

import com.openswipe.model.ActionNode
import com.openswipe.ui.util.actionCategories
import org.junit.Assert.*
import org.junit.Test

class ActionAvailabilityTest {
    @Test fun platformBoundariesAreInclusive() {
        for ((action, min) in listOf(ActionNode.Screenshot to 28, ActionNode.LockScreen to 28,
                ActionNode.SplitScreen to 24, ActionNode.SwitchLastApp to 24)) {
            assertNotNull(action.unavailableReason(min - 1))
            assertNull(action.unavailableReason(min))
        }
        assertNull(ActionNode.Browser.unavailableReason(26))
        assertNotNull(ActionNode.ToggleFlashlight.unavailableReason(35))
    }

    @Test fun allActionsHaveOneGroupAndStableIds() {
        val fixed = ActionNode.allFixed
        val launcher = ActionNode.LaunchApp("example.target", "Example")
        val catalog = actionCategories(fixed + launcher).flatMap { it.second }
        assertEquals((fixed + launcher).toSet(), catalog.toSet())
        assertEquals(fixed.size + 1, catalog.size)
        fixed.forEach { assertEquals(it, ActionNode.fromId(it.id)) }
        assertEquals(launcher.packageName, (ActionNode.fromId(launcher.id) as ActionNode.LaunchApp).packageName)
    }
}
