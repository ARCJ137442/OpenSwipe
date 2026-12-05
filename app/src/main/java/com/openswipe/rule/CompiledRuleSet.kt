package com.openswipe.rule

import com.openswipe.model.ActionNode
import com.openswipe.model.GestureType
import com.openswipe.model.TriggerMode
import com.openswipe.overlay.Edge

class CompiledRuleSet(
    private val table: Map<Edge, Map<GestureType, List<CompiledSection>>>,
) {
    /**
     * Core matching method. The caller normally resolves the rule at DOWN
     * and binds the returned section to the gesture session.
     *
     * Sections are half-open [start, end); the final section includes 1.0.
     */
    fun match(edge: Edge, gestureType: GestureType, sectionRatio: Float): CompiledSection? {
        val sections = table[edge]?.get(gestureType) ?: return null
        for (section in sections) {
            if (sectionRatio < section.start) return null
            if (sectionRatio < section.end || (section.end >= 1f && sectionRatio == 1f)) return section
        }
        return null
    }

    /** All sections on an edge, sorted by start. */
    fun sectionsFor(edge: Edge): List<CompiledSection> =
        table[edge]?.values?.flatten()?.sortedBy { it.start } ?: emptyList()

    /** Whether any rules exist for the given edge (any gesture type). */
    fun hasRulesFor(edge: Edge): Boolean = table[edge]?.values?.any { it.isNotEmpty() } == true

    /** Total number of compiled sections (actions) for a given edge across all gesture types. */
    fun ruleCountFor(edge: Edge): Int =
        table[edge]?.values?.sumOf { it.size } ?: 0

    /** Total number of compiled sections across all edges. */
    fun totalRuleCount(): Int =
        table.values.sumOf { gestures -> gestures.values.sumOf { it.size } }

    companion object {
        val EMPTY = CompiledRuleSet(emptyMap())
    }
}

data class CompiledSection(
    val ruleId: String,
    val start: Float,
    val end: Float,
    val action: ActionNode,
    val triggerMode: TriggerMode,
) {
    /** Half-open [start, end); the final section includes 1.0. */
    fun containsSectionRatio(position: Float): Boolean {
        if (position < start) return false
        return position < end || (end >= 1f && position == 1f)
    }
}
