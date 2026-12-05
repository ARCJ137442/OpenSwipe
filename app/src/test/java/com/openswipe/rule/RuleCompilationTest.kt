package com.openswipe.rule

import com.openswipe.model.ActionNode
import com.openswipe.model.GestureRule
import com.openswipe.model.GestureType
import com.openswipe.model.SectionRange
import com.openswipe.model.TriggerMode
import com.openswipe.model.TriggerNode
import com.openswipe.overlay.Edge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleCompilationTest {

    private fun rule(
        id: String,
        edge: Edge,
        start: Float,
        end: Float,
        mode: TriggerMode,
        action: ActionNode = ActionNode.Back,
        enabled: Boolean = true,
    ) = GestureRule(
        id = id,
        trigger = TriggerNode(edge, SectionRange(start, end), GestureType.SWIPE),
        action = action,
        enabled = enabled,
        triggerMode = mode,
    )

    @Test
    fun perSectionModeIsPreservedInsteadOfAggregatedPerEdge() {
        val compiled = GestureRuleGraph(
            listOf(
                rule("swipe", Edge.LEFT, 0f, 0.5f, TriggerMode.SWIPE, ActionNode.Back),
                rule("touch", Edge.LEFT, 0.5f, 1f, TriggerMode.TOUCH, ActionNode.Home),
            )
        ).compile()

        val sections = compiled.sectionsFor(Edge.LEFT)
        assertEquals(2, sections.size)
        assertEquals(TriggerMode.SWIPE, sections[0].triggerMode)
        assertEquals(TriggerMode.TOUCH, sections[1].triggerMode)
        assertEquals("swipe", sections[0].ruleId)
        assertEquals("touch", sections[1].ruleId)
    }

    @Test
    fun adjacentSectionsUseHalfOpenEndpointsAndFinalIncludesOne() {
        val compiled = GestureRuleGraph(
            listOf(
                rule("first", Edge.BOTTOM, 0f, 0.5f, TriggerMode.SWIPE, ActionNode.Back),
                rule("second", Edge.BOTTOM, 0.5f, 1f, TriggerMode.SWIPE, ActionNode.Home),
            )
        ).compile()

        assertEquals("first", compiled.match(Edge.BOTTOM, GestureType.SWIPE, 0.49f)?.ruleId)
        assertEquals("second", compiled.match(Edge.BOTTOM, GestureType.SWIPE, 0.5f)?.ruleId)
        assertEquals("second", compiled.match(Edge.BOTTOM, GestureType.SWIPE, 1f)?.ruleId)
        assertNull(compiled.match(Edge.BOTTOM, GestureType.SWIPE, 1.01f))
    }

    @Test
    fun disabledRulesAreNotCompiled() {
        val compiled = GestureRuleGraph(
            listOf(
                rule("disabled", Edge.RIGHT, 0f, 1f, TriggerMode.SWIPE, enabled = false),
            )
        ).compile()

        assertFalse(compiled.hasRulesFor(Edge.RIGHT))
        assertTrue(compiled.sectionsFor(Edge.RIGHT).isEmpty())
        assertNull(compiled.match(Edge.RIGHT, GestureType.SWIPE, 0.5f))
    }

    @Test
    fun sectionRangeUsesHalfOpenSemantics() {
        val first = SectionRange(0f, 0.5f)
        val last = SectionRange(0.5f, 1f)
        assertTrue(first.contains(0f))
        assertTrue(first.contains(0.499f))
        assertFalse(first.contains(0.5f))
        assertTrue(last.contains(0.5f))
        assertTrue(last.contains(1f))
        assertFalse(last.contains(1.0001f))
    }

    @Test
    fun ruleValidatorStillRejectsOverlappingSections() {
        val rules = listOf(
            rule("a", Edge.LEFT, 0f, 0.6f, TriggerMode.SWIPE),
            rule("b", Edge.LEFT, 0.5f, 1f, TriggerMode.TOUCH),
        )
        val conflicts = GestureRuleGraph(rules).validate()
        assertNotNull(conflicts)
        assertEquals(1, conflicts.size)
    }
}
