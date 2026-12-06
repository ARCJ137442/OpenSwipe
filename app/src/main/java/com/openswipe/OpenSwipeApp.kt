package com.openswipe

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.openswipe.diag.Diag
import com.openswipe.gesture.GestureConfig
import com.openswipe.gesture.ReplayPolicy
import com.openswipe.model.*
import com.openswipe.overlay.Edge
import com.openswipe.rule.RuleSerializer.toGestureRuleGraph
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.IOException
import kotlin.math.roundToInt

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class OpenSwipeApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val reloads = MutableStateFlow(0)
    private val uiOwners = mutableSetOf<Any>()
    private val _uiForeground = MutableStateFlow(false)

    /** The app's own UI is resumed. Sensors stay off so the UI and practice area get real touches. */
    internal val uiForeground = _uiForeground.asStateFlow()

    internal fun setUiForeground(owner: Any, foreground: Boolean) {
        val changed = if (foreground) uiOwners.add(owner) else uiOwners.remove(owner)
        val value = uiOwners.isNotEmpty()
        if (changed || _uiForeground.value != value) {
            _uiForeground.value = value
            Diag.note("uiForeground", value.toString())
            Diag.i("App", "uiForeground=$value owners=${uiOwners.size}")
        }
    }

    internal lateinit var wallpaperSurfaces: StateFlow<Boolean>
        private set
    /** Hide the task from Recents while the accessibility/keep-alive service keeps running. */
    internal lateinit var hideFromRecents: StateFlow<Boolean>
        private set

    // A committed editor change survives an immediate Back or tab switch.
    fun save(change: suspend () -> Unit) {
        appScope.launch(Dispatchers.Main.immediate) {
            try {
                change()
            } catch (error: IOException) {
                Diag.e("Config", "save failed", error)
                Toast.makeText(this@OpenSwipeApp, "设置保存失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    lateinit var gestureConfigFlow: StateFlow<GestureConfig>
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()
        Diag.init(this)
        installCrashLogger()
        gestureConfigFlow = reloads.flatMapLatest { readSettings() }
            .stateIn(appScope, SharingStarted.Eagerly, GestureConfig())
        wallpaperSurfaces = reloads.flatMapLatest {
            settingsDataStore.data.map { it[WALLPAPER_SURFACES] ?: true }.catch { error ->
                if (error is CancellationException) throw error
                Diag.e("Config", "wallpaper read failed", error)
                emit(true)
            }
        }.stateIn(appScope, SharingStarted.Eagerly, true)
        hideFromRecents = reloads.flatMapLatest {
            settingsDataStore.data.map { it[HIDE_FROM_RECENTS] ?: true }.catch { error ->
                if (error is CancellationException) throw error
                Diag.e("Config", "recents preference read failed", error)
                emit(true)
            }
        }.stateIn(appScope, SharingStarted.Eagerly, true)
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Diag.e("Crash", "uncaught on ${thread.name}", error)
            Diag.flushBlocking()
            if (previous != null) previous.uncaughtException(thread, error)
            else android.os.Process.killProcess(android.os.Process.myPid())
        }
    }

    internal fun reloadSettings() {
        Diag.i("Config", "reload requested")
        reloads.update { it + 1 }
    }

    private fun readSettings(): Flow<GestureConfig> = flow {
        settingsDataStore.edit { prefs ->
            if (prefs[EDGES] == null) {
                val restored = restore(prefs)
                if (restored.writeV2) prefs[EDGES] = EdgeConfigJson.encode(restored.edges)
            }
            if (prefs[GEOMETRY_V2] != true) {
                // Old defaults (20dp sides / 40dp bottom) reach into the IME key row.
                // Migrate only untouched defaults; custom values are preserved.
                val (width, height) = TriggerGeometry.migrated(prefs[WIDTH], prefs[HEIGHT])
                prefs[WIDTH] = width
                prefs[HEIGHT] = height
                prefs[GEOMETRY_V2] = true
                Diag.i("Config", "trigger geometry migrated to thin defaults: ${prefs[WIDTH]}dp / ${prefs[HEIGHT]}dp")
            }
            if (prefs[GEOMETRY_V3] != true) {
                // The first thin migration also shrank the side bands; side bands do not
                // collide with the IME, so restore the 1.1.0 side default once.
                if (prefs[WIDTH] == 10f && prefs[HEIGHT] == 10f) {
                    prefs[WIDTH] = GestureDefaults.TRIGGER_WIDTH_DP
                }
                prefs[GEOMETRY_V3] = true
                Diag.i("Config", "side trigger default: ${prefs[WIDTH]}dp / bottom ${prefs[HEIGHT]}dp")
            }
        }
        emitAll(settingsDataStore.data.map { prefs ->
            val restored = restore(prefs)
            GestureConfig(
                ready = true, edges = restored.edges, configReadError = restored.readError,
                serviceEnabled = prefs[SERVICE] ?: true, feedbackEnabled = prefs[FEEDBACK] ?: true,
                soundEnabled = prefs[SOUND] ?: true, vibrationMs = prefs[VIBRATION] ?: 30,
                edgeTriggerWidthDp = prefs[WIDTH] ?: TriggerGeometry.DEFAULT_WIDTH_DP,
                bottomTriggerHeightDp = prefs[HEIGHT] ?: TriggerGeometry.DEFAULT_HEIGHT_DP,
                dampingFactor = (prefs[DAMPING] ?: GestureDefaults.DAMPING).coerceIn(GestureDefaults.DAMPING_RANGE),
                minSwipeThresholdPx = (prefs[MIN_SWIPE] ?: GestureDefaults.MIN_SWIPE_PX).coerceIn(GestureDefaults.MIN_SWIPE_RANGE),
                peakThreshold = (prefs[PEAK] ?: GestureDefaults.PEAK_PX).coerceIn(GestureDefaults.PEAK_RANGE),
                navigationHintDismissed = prefs[HINT] ?: false,
                developerOverlay = prefs[DEVELOPER_OVERLAY] ?: false,
                replayPolicy = prefs[REPLAY_POLICY]?.let { stored ->
                    runCatching { ReplayPolicy.valueOf(stored) }.getOrNull()
                } ?: ReplayPolicy.recommended,
            ).also { config ->
                val summary = config.edges.entries.joinToString(" ") {
                    "${it.key}:${it.value.partitions.size}/${if (it.value.enabled) "on" else "off"}"
                }
                Diag.note("config", "ready=${config.ready} readError=${config.configReadError} service=${config.serviceEnabled} width=${config.edgeTriggerWidthDp} height=${config.bottomTriggerHeightDp} replay=${config.replayPolicy} $summary")
                if (config.configReadError) Diag.w("Config", "stored config unreadable; using defaults: $summary")
            }
        })
    }.catch { error ->
        if (error is CancellationException) throw error
        Diag.e("Config", "settings read failed; failing open with defaults", error)
        emit(GestureConfig(ready = true, configReadError = true, serviceEnabled = true))
    }

    private fun restore(prefs: Preferences): EdgeRestore = restoreEdges(prefs[EDGES], legacy = {
        val rules = prefs[LEGACY]?.toGestureRuleGraph()
        val edges = rules?.let { EdgeConfig.fromRules(it.rules) } ?: EdgeConfig.defaults()
        edges.mapValues { (edge, config) ->
            val oldKey = booleanPreferencesKey("edge_${edge.name.lowercase()}_enabled")
            config.copy(enabled = config.enabled && prefs[oldKey] != false)
        }
    })

    internal fun submitEdgeEdits(base: Map<Edge, EdgeConfig>, draft: Map<Edge, EdgeConfig>): Deferred<EdgeSaveResult> =
        appScope.async { commitEdges(base, draft) }

    private suspend fun commitEdges(
        base: Map<Edge, EdgeConfig>,
        draft: Map<Edge, EdgeConfig>,
    ): EdgeSaveResult {
        var result = EdgeSaveResult.UNREADABLE
        try {
            settingsDataStore.edit { prefs ->
                val restored = restore(prefs)
                if (restored.readError) return@edit
                val next = mergeEdgeEdits(current = restored.edges, base = base, draft = draft)
                if (next == null) {
                    result = EdgeSaveResult.CONFLICT
                } else {
                    if (next != restored.edges) prefs[EDGES] = EdgeConfigJson.encode(next)
                    result = EdgeSaveResult.SAVED
                }
            }
        } catch (error: IOException) {
            Diag.e("Config", "edge save failed", error)
            return EdgeSaveResult.WRITE_FAILED
        }
        Diag.i("Config", "edge save $result")
        return result
    }

    private suspend fun <T : Any> set(key: Preferences.Key<T>, value: T) {
        settingsDataStore.edit { it[key] = value }
    }

    suspend fun updateServiceEnabled(enabled: Boolean) = set(SERVICE, enabled)
    suspend fun updateSoundEnabled(enabled: Boolean) = set(SOUND, enabled)
    suspend fun updateVibrationMs(ms: Int) = set(VIBRATION, (ms.coerceIn(0, 100) / 5f).roundToInt() * 5)
    suspend fun updateFeedbackEnabled(enabled: Boolean) = set(FEEDBACK, enabled)
    suspend fun dismissNavigationHint() = set(HINT, true)
    suspend fun updateEdgeTriggerWidth(dp: Float) = set(WIDTH, dp.coerceIn(GestureDefaults.TRIGGER_WIDTH_RANGE))
    suspend fun updateBottomTriggerHeight(dp: Float) = set(HEIGHT, dp.coerceIn(GestureDefaults.TRIGGER_HEIGHT_RANGE))
    suspend fun updateDampingFactor(value: Float) = set(DAMPING, value.coerceIn(GestureDefaults.DAMPING_RANGE))
    suspend fun updateMinSwipeThreshold(value: Float) = set(MIN_SWIPE, value.coerceIn(GestureDefaults.MIN_SWIPE_RANGE))
    suspend fun updatePeakThreshold(value: Float) = set(PEAK, value.coerceIn(GestureDefaults.PEAK_RANGE))
    suspend fun updateReplayPolicy(policy: ReplayPolicy) = set(REPLAY_POLICY, policy.name)

    /** Restore every gesture default in one atomic write. */
    suspend fun resetGestureDefaults() = settingsDataStore.edit {
        it[WIDTH] = GestureDefaults.TRIGGER_WIDTH_DP
        it[HEIGHT] = GestureDefaults.TRIGGER_HEIGHT_DP
        it[DAMPING] = GestureDefaults.DAMPING
        it[MIN_SWIPE] = GestureDefaults.MIN_SWIPE_PX
        it[PEAK] = GestureDefaults.PEAK_PX
        it[REPLAY_POLICY] = ReplayPolicy.recommended.name
    }
    internal suspend fun updateWallpaperSurfaces(enabled: Boolean) = set(WALLPAPER_SURFACES, enabled)
    internal suspend fun updateDeveloperOverlay(enabled: Boolean) = set(DEVELOPER_OVERLAY, enabled)
    internal suspend fun updateHideFromRecents(enabled: Boolean) = set(HIDE_FROM_RECENTS, enabled)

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
        private val DAMPING = floatPreferencesKey("gesture_damping")
        private val MIN_SWIPE = floatPreferencesKey("min_swipe_threshold_px")
        private val PEAK = floatPreferencesKey("feedback_peak_px")
        private val REPLAY_POLICY = stringPreferencesKey("replay_policy")
        private val WALLPAPER_SURFACES = booleanPreferencesKey("wallpaper_surfaces")
        private val DEVELOPER_OVERLAY = booleanPreferencesKey("developer_overlay")
        private val HIDE_FROM_RECENTS = booleanPreferencesKey("hide_from_recents")
        private val GEOMETRY_V2 = booleanPreferencesKey("trigger_geometry_v2")
        private val GEOMETRY_V3 = booleanPreferencesKey("trigger_geometry_v3")
    }
}
