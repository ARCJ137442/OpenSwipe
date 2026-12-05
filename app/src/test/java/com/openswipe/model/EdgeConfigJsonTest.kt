package com.openswipe.model

import com.openswipe.overlay.Edge
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class EdgeConfigJsonTest {
    @Test fun v2WithoutDirectionRetainsTouchAndUsesRecommendedDirection() {
        val json = """
            {"version":2,"edges":[
              {"edge":"LEFT","enabled":true,"partitions":[{"color":-1,"primary":{"id":"back"},"secondary":{"id":"no_action"},"secondaryDistancePx":120,"triggerMode":"TOUCH"}]},
              {"edge":"RIGHT","enabled":false,"partitions":[{"color":-2,"primary":{"id":"no_action"},"secondary":{"id":"home"},"secondaryDistancePx":55,"enabled":false,"triggerMode":"SWIPE"}]},
              {"edge":"BOTTOM","enabled":true,"partitions":[{"color":-3,"primary":{"id":"launch_app:sample.app","appName":"Sample"},"secondary":{"id":"recents"},"secondaryDistancePx":200,"triggerMode":"SWIPE"}]}
            ]}
        """.trimIndent()
        val edges = EdgeConfigJson.decode(json)
        val left = edges.getValue(Edge.LEFT).partitions.single()
        assertEquals(TriggerMode.TOUCH, left.triggerMode)
        assertEquals(TouchDirection.INWARD, left.touchDirection)
        assertNull(left.touchDirectionOverride)
        assertTrue(edges.getValue(Edge.LEFT).parkedPartitions.isEmpty())
        assertTrue(left.enabled)
        assertFalse(edges.getValue(Edge.RIGHT).enabled)
        assertFalse(edges.getValue(Edge.RIGHT).partitions.single().enabled)
        assertEquals(ActionNode.LaunchApp("sample.app", "Sample"), edges.getValue(Edge.BOTTOM).partitions.single().primary)
        assertEquals(edges, EdgeConfigJson.decode(EdgeConfigJson.encode(edges)))
    }

    @Test fun savedParkingAndExplicitDirectionRoundTripWithoutChangingActiveV2Fields() {
        val defaults = EdgeConfig.defaults()
        val edited = defaults.getValue(Edge.BOTTOM).resized(3).updatePartition(2) {
            it.copy(primary = ActionNode.Recents, secondary = ActionNode.Back, color = 0xCC123456.toInt(),
                triggerMode = TriggerMode.TOUCH, touchDirectionOverride = TouchDirection.ANY_DIRECTION)
        }.updatePartition(0) { it.copy(touchDirectionOverride = TouchDirection.INWARD) }
        val parked = edited.resized(1)
        val storage = EdgeConfigJson.encode(defaults + (Edge.BOTTOM to parked))
        val root = JSONObject(storage)
        val bottom = root.getJSONArray("edges").getJSONObject(2)
        assertEquals(3, root.getInt("version"))
        assertEquals(1, bottom.getJSONArray("partitions").length())
        assertEquals("INWARD", bottom.getJSONArray("partitions").getJSONObject(0).getString("touchDirection"))
        assertEquals(2, bottom.getJSONArray("parkedPartitions").length())
        val restored = EdgeConfigJson.decode(storage).getValue(Edge.BOTTOM)
        assertEquals(parked, restored)
        assertEquals(edited, restored.resized(3))
    }

    @Test fun malformedExtensionDoesNotSilentlyFallbackOrRequestOverwrite() {
        val defaults = EdgeConfig.defaults()
        val changed = defaults.getValue(Edge.LEFT).updatePartition(0) {
            it.copy(touchDirectionOverride = TouchDirection.ANY_DIRECTION)
        }
        val raw = EdgeConfigJson.encode(defaults + (Edge.LEFT to changed)).replace("ANY_DIRECTION", "invalid")
        val restored = restoreEdges(raw, legacy = { throw AssertionError("Do not read v1 on invalid v2") })
        assertTrue(restored.readError)
        assertFalse(restored.writeV2)
        assertEquals(defaults, restored.edges)
    }

    @Test fun customHttpAndNotificationActionsRoundTripWithLegacyFallback() {
        val http = ActionNode.HttpAction(
            method = HttpMethod.POST,
            url = "https://example.com/hook",
            headers = listOf(HttpHeader("X-Token", "secret")),
            body = "{\"event\":\"swipe\"}",
            timeoutMs = 8000,
            followRedirects = false,
        )
        val notify = ActionNode.Notify("标题", "正文", NotificationImportance.HIGH, silent = true)
        val left = EdgeConfig.defaults().getValue(Edge.LEFT).updatePartition(0) {
            it.copy(primary = http, secondary = notify)
        }
        val edges = EdgeConfig.defaults() + (Edge.LEFT to left)
        val raw = EdgeConfigJson.encode(edges)
        val root = JSONObject(raw)
        assertEquals(3, root.getInt("version"))
        val partition = root.getJSONArray("edges").getJSONObject(0)
            .getJSONArray("partitions").getJSONObject(0)
        assertEquals("no_action", partition.getJSONObject("primary").getString("id"))
        assertEquals("http", partition.getJSONObject("primary").getJSONObject("custom").getString("type"))
        val decoded = EdgeConfigJson.decode(raw)
        assertEquals(http, decoded.getValue(Edge.LEFT).partitions[0].primary)
        assertEquals(notify, decoded.getValue(Edge.LEFT).partitions[0].secondary)
    }

    @Test fun unknownCustomTypeFailsClosedInsteadOfBecomingAnAction() {
        val raw = EdgeConfigJson.encode(EdgeConfig.defaults())
            .replace("\"version\":3", "\"version\":3")
        val damaged = raw.replaceFirst("\"id\":\"back\"", "\"id\":\"no_action\",\"custom\":{\"type\":\"shell\",\"command\":\"id\"}")
        val restored = restoreEdges(damaged, legacy = { throw AssertionError("Do not read v1") })
        assertTrue(restored.readError)
        assertEquals(EdgeConfig.defaults(), restored.edges)
    }
}
