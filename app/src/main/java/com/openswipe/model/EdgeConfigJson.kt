package com.openswipe.model

import com.openswipe.overlay.Edge
import org.json.JSONArray
import org.json.JSONObject

internal object EdgeConfigJson {
    fun encode(edges: Map<Edge, EdgeConfig>): String {
        val array = JSONArray()
        for (edge in Edge.entries) {
            val config = edges.getValue(edge)
            val partitions = JSONArray()
            for (p in config.partitions) {
                partitions.put(JSONObject().put("color", p.color).put("primary", action(p.primary))
                    .put("secondary", action(p.secondary)).put("secondaryDistancePx", p.secondaryDistancePx.toDouble())
                    .put("enabled", p.enabled).put("triggerMode", p.triggerMode.name))
            }
            array.put(JSONObject().put("edge", edge.name).put("enabled", config.enabled).put("partitions", partitions))
        }
        return JSONObject().put("version", 2).put("edges", array).toString()
    }

    fun decode(raw: String): Map<Edge, EdgeConfig> {
        val root = JSONObject(raw)
        require(root.getInt("version") == 2)
        val array = root.getJSONArray("edges")
        require(array.length() == Edge.entries.size)
        val result = mutableMapOf<Edge, EdgeConfig>()
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val edge = Edge.valueOf(item.getString("edge"))
            require(edge !in result)
            val list = item.getJSONArray("partitions")
            require(list.length() in 1..EdgeConfig.limit(edge))
            val partitions = List(list.length()) { index ->
                val p = list.getJSONObject(index)
                val distance = p.getDouble("secondaryDistancePx").toFloat()
                require(distance.isFinite())
                PartitionConfig(
                    primary = readAction(p.getJSONObject("primary")),
                    secondary = readAction(p.getJSONObject("secondary")),
                    color = p.getLong("color").toInt(),
                    secondaryDistancePx = distance.coerceIn(31f, 200f),
                    triggerMode = TriggerMode.valueOf(p.getString("triggerMode")),
                    enabled = if (p.has("enabled")) p.getBoolean("enabled") else true,
                )
            }
            result[edge] = EdgeConfig(edge, item.getBoolean("enabled"), partitions)
        }
        return result
    }

    private fun action(node: ActionNode) = JSONObject().apply {
        put("id", node.id)
        if (node is ActionNode.LaunchApp) put("appName", node.appName)
    }

    private fun readAction(json: JSONObject): ActionNode {
        val node = requireNotNull(ActionNode.fromId(json.getString("id")))
        return if (node is ActionNode.LaunchApp) node.copy(appName = json.optString("appName", node.packageName)) else node
    }
}
