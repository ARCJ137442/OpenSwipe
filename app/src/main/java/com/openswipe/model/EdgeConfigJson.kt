package com.openswipe.model

import com.openswipe.overlay.Edge
import org.json.JSONArray
import org.json.JSONObject

internal object EdgeConfigJson {
    fun encode(edges: Map<Edge, EdgeConfig>): String {
        val array = JSONArray()
        Edge.entries.forEach { edge -> array.put(encodeEdge(edges.getValue(edge))) }
        return JSONObject().put("version", 3).put("edges", array).toString()
    }

    fun decode(raw: String): Map<Edge, EdgeConfig> {
        val root = JSONObject(raw)
        require(root.getInt("version") in 2..3)
        val array = root.getJSONArray("edges")
        require(array.length() == Edge.entries.size)
        val result = mutableMapOf<Edge, EdgeConfig>()
        for (i in 0 until array.length()) {
            val config = decodeEdge(array.getJSONObject(i))
            require(config.edge !in result)
            result[config.edge] = config
        }
        return result
    }

    fun encodeEdge(config: EdgeConfig): JSONObject = JSONObject()
        .put("edge", config.edge.name)
        .put("enabled", config.enabled)
        .put("partitions", writePartitions(config.partitions))
        .apply {
            config.triggerThicknessDp?.let { put("triggerDp", it.toDouble()) }
            // Older v2 builds can still read the active array; only newer builds can restore the tail.
            if (config.parkedPartitions.isNotEmpty()) put("parkedPartitions", writePartitions(config.parkedPartitions))
        }

    fun decodeEdge(item: JSONObject): EdgeConfig {
        val edge = Edge.valueOf(item.getString("edge"))
        val active = item.getJSONArray("partitions")
        val parked = if (item.has("parkedPartitions")) item.getJSONArray("parkedPartitions") else JSONArray()
        require(active.length() in 1..EdgeConfig.limit(edge) && parked.length() <= EdgeConfig.limit(edge) - active.length())
        val thickness = if (item.has("triggerDp")) {
            val range = if (edge == Edge.BOTTOM) GestureDefaults.TRIGGER_HEIGHT_RANGE else GestureDefaults.TRIGGER_WIDTH_RANGE
            item.getDouble("triggerDp").toFloat().coerceIn(range)
        } else null
        return EdgeConfig(edge, item.getBoolean("enabled"), readPartitions(active), readPartitions(parked), thickness)
    }

    private fun writePartitions(parts: List<PartitionConfig>) = JSONArray().apply {
        parts.forEach { p ->
            put(JSONObject().put("color", p.color).put("primary", action(p.primary))
                .put("secondary", action(p.secondary)).put("secondaryDistancePx", p.secondaryDistancePx.toDouble())
                .put("enabled", p.enabled).put("triggerMode", p.triggerMode.name).apply {
                    p.touchDirectionOverride?.let { put("touchDirection", it.name) }
                })
        }
    }

    private fun readPartitions(list: JSONArray) = List(list.length()) { index ->
        val p = list.getJSONObject(index)
        val distance = p.getDouble("secondaryDistancePx").toFloat()
        require(distance.isFinite())
        PartitionConfig(
            primary = readAction(p.getJSONObject("primary")),
            secondary = readAction(p.getJSONObject("secondary")),
            color = p.getLong("color").toInt(),
            secondaryDistancePx = distance.coerceIn(PartitionConfig.SECONDARY_DISTANCE_RANGE),
            triggerMode = TriggerMode.valueOf(p.getString("triggerMode")),
            enabled = if (p.has("enabled")) p.getBoolean("enabled") else true,
            touchDirectionOverride = if (p.has("touchDirection")) TouchDirection.valueOf(p.getString("touchDirection")) else null,
        )
    }

    private fun action(node: ActionNode) = JSONObject().apply {
        when (node) {
            is ActionNode.HttpAction -> {
                // Legacy fallback: older builds read this action as NoAction instead
                // of failing the whole configuration. New builds read "custom".
                put("id", "no_action")
                put("custom", JSONObject().put("type", "http")
                    .put("method", node.method.name)
                    .put("url", node.url)
                    .put("headers", JSONArray().apply {
                        node.headers.forEach { h -> put(JSONObject().put("name", h.name).put("value", h.value)) }
                    })
                    .put("body", node.body)
                    .put("timeoutMs", node.timeoutMs.coerceIn(ActionDefaults.HTTP_TIMEOUT_RANGE))
                    .put("followRedirects", node.followRedirects))
            }
            is ActionNode.Notify -> {
                put("id", "no_action")
                put("custom", JSONObject().put("type", "notify")
                    .put("title", node.title)
                    .put("text", node.text)
                    .put("importance", node.importance.name)
                    .put("silent", node.silent))
            }
            else -> {
                put("id", node.id)
                if (node is ActionNode.LaunchApp) put("appName", node.appName)
            }
        }
    }

    private fun readAction(json: JSONObject): ActionNode {
        json.optJSONObject("custom")?.let { return readCustom(it) }
        val node = requireNotNull(ActionNode.fromId(json.getString("id")))
        return if (node is ActionNode.LaunchApp) node.copy(appName = json.optString("appName", node.packageName)) else node
    }

    private fun readCustom(json: JSONObject): ActionNode = when (val type = json.getString("type")) {
        "http" -> ActionNode.HttpAction(
            method = HttpMethod.valueOf(json.optString("method", HttpMethod.GET.name)),
            url = json.getString("url"),
            headers = json.optJSONArray("headers")?.let { list ->
                List(list.length()) { i ->
                    val h = list.getJSONObject(i)
                    HttpHeader(h.getString("name"), h.getString("value"))
                }
            } ?: emptyList(),
            body = json.optString("body", ""),
            timeoutMs = json.optInt("timeoutMs", ActionDefaults.HTTP_TIMEOUT_MS)
                .coerceIn(ActionDefaults.HTTP_TIMEOUT_RANGE),
            followRedirects = json.optBoolean("followRedirects", true),
        )
        "notify" -> ActionNode.Notify(
            title = json.optString("title", ActionDefaults.NOTIFY_TITLE),
            text = json.optString("text", ActionDefaults.NOTIFY_TEXT),
            importance = NotificationImportance.valueOf(json.optString("importance", NotificationImportance.DEFAULT.name)),
            silent = json.optBoolean("silent", false),
        )
        else -> throw IllegalArgumentException("Unknown custom action type: $type")
    }
}
