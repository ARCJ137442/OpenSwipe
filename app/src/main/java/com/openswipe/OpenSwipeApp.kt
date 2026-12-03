package com.openswipe

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.openswipe.gesture.GestureConfig
import com.openswipe.model.*
import com.openswipe.overlay.Edge
import com.openswipe.rule.GestureRuleGraph
import com.openswipe.rule.RuleSerializer.toGestureRuleGraph
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.IOException
import kotlin.math.roundToInt

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class OpenSwipeApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // A committed editor change survives an immediate Back or tab switch.
    fun save(change: suspend () -> Unit) {
        appScope.launch(Dispatchers.Main.immediate) {
            try {
                change()
            } catch (_: IOException) {
                android.widget.Toast.makeText(this@OpenSwipeApp, "设置保存失败，请重试", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    lateinit var gestureConfigFlow: StateFlow<GestureConfig>
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        gestureConfigFlow = flow {
            settingsDataStore.edit { prefs ->
                if (prefs[EDGES] == null) {
                    val restored = restore(prefs)
                    if (restored.writeV2) prefs[EDGES] = EdgeConfigJson.encode(restored.edges)
                }
            }
            emitAll(settingsDataStore.data.map { prefs ->
                val restored = restore(prefs)
                GestureConfig(
                    ready = true, edges = restored.edges, configReadError = restored.readError,
                    serviceEnabled = prefs[SERVICE] ?: true, feedbackEnabled = prefs[FEEDBACK] ?: true,
                    soundEnabled = prefs[SOUND] ?: true, vibrationMs = prefs[VIBRATION] ?: 30,
                    edgeTriggerWidthDp = prefs[WIDTH] ?: 20f, bottomTriggerHeightDp = prefs[HEIGHT] ?: 40f,
                    navigationHintDismissed = prefs[HINT] ?: false,
                )
            })
        }.catch { error ->
            if (error !is IOException) throw error
            emit(GestureConfig(ready = true, configReadError = true, serviceEnabled = false))
        }.stateIn(appScope, SharingStarted.Eagerly, GestureConfig())
    }

    private fun restore(prefs: Preferences): EdgeRestore = restoreEdges(prefs[EDGES], legacy = {
        val rules = prefs[LEGACY]?.toGestureRuleGraph()
        val edges = rules?.let { EdgeConfig.fromRules(it.rules) } ?: EdgeConfig.defaults()
        edges.mapValues { (edge, config) ->
            val oldKey = booleanPreferencesKey("edge_${edge.name.lowercase()}_enabled")
            config.copy(enabled = config.enabled && prefs[oldKey] != false)
        }
    })

    private suspend fun editEdges(change: (Map<Edge, EdgeConfig>) -> Map<Edge, EdgeConfig>) {
        settingsDataStore.edit { prefs ->
            val restored = restore(prefs)
            if (!restored.readError) prefs[EDGES] = EdgeConfigJson.encode(change(restored.edges))
        }
    }

    private suspend fun editEdge(edge: Edge, change: (EdgeConfig) -> EdgeConfig) =
        editEdges { all -> all + (edge to change(all.getValue(edge))) }

    suspend fun updateEdgeEnabled(edge: Edge, enabled: Boolean) = editEdge(edge) { it.copy(enabled = enabled) }
    suspend fun resizePartitions(edge: Edge, count: Int) = editEdge(edge) { it.resized(count) }
    suspend fun updatePartition(edge: Edge, index: Int, transform: (PartitionConfig) -> PartitionConfig) =
        editEdge(edge) { config ->
            config.copy(partitions = config.partitions.mapIndexed { i, p -> if (i == index) transform(p) else p })
        }

    suspend fun applyRules(graph: GestureRuleGraph) = editEdges { EdgeConfig.fromRules(graph.rules) }

    // Compatibility with the original rule view model; edits always target v2.
    suspend fun loadSavedRules(): GestureRuleGraph {
        val edges = restore(settingsDataStore.data.first()).edges
        return GestureRuleGraph(edges.values.flatMap { config ->
            val n = config.partitions.size.toFloat()
            config.partitions.mapIndexed { i, p ->
                GestureRule("${config.edge}_$i", TriggerNode(config.edge, SectionRange(i/n, (i+1)/n), GestureType.SWIPE),
                    p.primary, config.enabled && p.enabled, p.triggerMode)
            }
        })
    }

    private suspend fun <T : Any> set(key: Preferences.Key<T>, value: T) { settingsDataStore.edit { it[key] = value } }
    suspend fun updateServiceEnabled(enabled: Boolean) = set(SERVICE, enabled)
    suspend fun updateSoundEnabled(enabled: Boolean) = set(SOUND, enabled)
    suspend fun updateVibrationMs(ms: Int) = set(VIBRATION, (ms.coerceIn(0, 100) / 5f).roundToInt() * 5)
    suspend fun updateFeedbackEnabled(enabled: Boolean) = set(FEEDBACK, enabled)
    suspend fun dismissNavigationHint() = set(HINT, true)
    suspend fun updateEdgeTriggerWidth(dp: Float) = set(WIDTH, dp.coerceIn(10f, 50f))
    suspend fun updateBottomTriggerHeight(dp: Float) = set(HEIGHT, dp.coerceIn(20f, 80f))

    companion object {
        private val EDGES = stringPreferencesKey("edge_config_json_v2")
        private val LEGACY = stringPreferencesKey("gesture_rules_json")
        private val SERVICE = booleanPreferencesKey("gestures_enabled")
        private val FEEDBACK = booleanPreferencesKey("edge_feedback_enabled")
        private val SOUND = booleanPreferencesKey("sound_on_swipe")
        private val VIBRATION = intPreferencesKey("vibration_ms")
        private val HINT = booleanPreferencesKey("navigation_hint_dismissed")
        private val WIDTH = floatPreferencesKey("edge_trigger_width_dp")
        private val HEIGHT = floatPreferencesKey("bottom_trigger_height_dp")
        private lateinit var instance: OpenSwipeApp
        fun getInstance(): OpenSwipeApp = instance
    }
}
