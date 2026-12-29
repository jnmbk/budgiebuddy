package com.muhabbetkusum.app.data

import android.content.Context
import android.content.SharedPreferences
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BodyBuild
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgieCatalog
import com.muhabbetkusum.app.model.CereType
import com.muhabbetkusum.app.model.EyeType
import com.muhabbetkusum.app.model.ScreenOffNotificationMode
import com.muhabbetkusum.app.model.ThroatSpotStyle
import com.muhabbetkusum.app.model.WingPattern
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide SharedPreferences-backed reactive repository keeping App, Floating Overlay,
 * Live Wallpaper, and Home Screen Widget instantaneously synchronized (including optional 2nd companion bird).
 */
class BudgieRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _appearance = MutableStateFlow(loadAppearance(prefix = "", defaultPresetId = "light_green"))
    val appearance: StateFlow<BudgieAppearance> = _appearance.asStateFlow()

    private val _companionAppearance = MutableStateFlow(loadAppearance(prefix = "comp_", defaultPresetId = "skyblue"))
    val companionAppearance: StateFlow<BudgieAppearance> = _companionAppearance.asStateFlow()

    private val _careState = MutableStateFlow(loadCareState())
    val careState: StateFlow<BudgieCareState> = _careState.asStateFlow()

    private val _overlayActive = MutableStateFlow(false)
    val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _appearance.value = loadAppearance(prefix = "", defaultPresetId = "light_green")
        _companionAppearance.value = loadAppearance(prefix = "comp_", defaultPresetId = "skyblue")
        _careState.value = loadCareState()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun setOverlayActive(active: Boolean) {
        _overlayActive.value = active
    }

    fun updateAppearance(newAppearance: BudgieAppearance) {
        _appearance.value = newAppearance
        saveAppearance(prefix = "", a = newAppearance)
    }

    fun updateCompanionAppearance(newAppearance: BudgieAppearance) {
        _companionAppearance.value = newAppearance
        saveAppearance(prefix = "comp_", a = newAppearance)
    }

    private fun saveAppearance(prefix: String, a: BudgieAppearance) {
        prefs.edit()
            .putString(prefix + KEY_PRESET_ID, a.presetId)
            .putInt(prefix + KEY_HEAD_COLOR, a.headColor)
            .putInt(prefix + KEY_UPPER_COLOR, a.upperBodyColor)
            .putInt(prefix + KEY_LOWER_COLOR, a.lowerBodyColor)
            .putInt(prefix + KEY_WING_COLOR, a.wingColor)
            .putInt(prefix + KEY_TAIL_COLOR, a.tailColor)
            .putInt(prefix + KEY_CHEEK_COLOR, a.cheekColor)
            .putString(prefix + KEY_WING_PATTERN, a.wingPattern.name)
            .putString(prefix + KEY_CERE_TYPE, a.cereType.name)
            .putString(prefix + KEY_EYE_TYPE, a.eyeType.name)
            .putString(prefix + KEY_THROAT_SPOTS, a.throatSpots.name)
            .putString(prefix + KEY_BODY_BUILD, a.bodyBuild.name)
            .apply()
    }

    fun updateCareState(transform: (BudgieCareState) -> BudgieCareState): BudgieCareState {
        val next = transform(_careState.value)
        _careState.value = next
        saveCareState(next)
        return next
    }

    fun refreshVitals(nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { BudgieSleepAndCareLogic.advanceVitals(it, nowMs) }
    }

    fun feedBird(nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { BudgieSleepAndCareLogic.applyFeed(it, nowMs) }
    }

    fun waterBird(nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { BudgieSleepAndCareLogic.applyWater(it, nowMs) }
    }

    fun petBird(nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { BudgieSleepAndCareLogic.applyPet(it, nowMs) }
    }

    fun startDayNap(durationMinutes: Int = 15, nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { BudgieSleepAndCareLogic.startDayNap(it, nowMs, durationMinutes) }
    }

    fun wakeFromNap(nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { BudgieSleepAndCareLogic.wakeFromNap(it, nowMs) }
    }

    fun hideBirdForMinutes(minutes: Int = 5, nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { it.copy(hiddenUntilMs = nowMs + minutes * 60_000L, lastUpdatedMs = nowMs) }
    }

    fun recallBirdNow(nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return updateCareState { it.copy(hiddenUntilMs = 0L, lastUpdatedMs = nowMs) }
    }

    fun saveOverlayPosition(x: Int, y: Int) {
        updateCareState { it.copy(overlayX = x, overlayY = y) }
    }

    private fun loadAppearance(prefix: String, defaultPresetId: String): BudgieAppearance {
        val default = BudgieCatalog.presetById(defaultPresetId)?.appearance
            ?: BudgieCatalog.presets.first().appearance
        return BudgieAppearance(
            presetId = prefs.getString(prefix + KEY_PRESET_ID, default.presetId) ?: default.presetId,
            headColor = prefs.getInt(prefix + KEY_HEAD_COLOR, default.headColor),
            upperBodyColor = prefs.getInt(prefix + KEY_UPPER_COLOR, default.upperBodyColor),
            lowerBodyColor = prefs.getInt(prefix + KEY_LOWER_COLOR, default.lowerBodyColor),
            wingColor = prefs.getInt(prefix + KEY_WING_COLOR, default.wingColor),
            tailColor = prefs.getInt(prefix + KEY_TAIL_COLOR, default.tailColor),
            cheekColor = prefs.getInt(prefix + KEY_CHEEK_COLOR, default.cheekColor),
            wingPattern = runCatching {
                WingPattern.valueOf(prefs.getString(prefix + KEY_WING_PATTERN, default.wingPattern.name)!!)
            }.getOrDefault(default.wingPattern),
            cereType = runCatching {
                CereType.valueOf(prefs.getString(prefix + KEY_CERE_TYPE, default.cereType.name)!!)
            }.getOrDefault(default.cereType),
            eyeType = runCatching {
                EyeType.valueOf(prefs.getString(prefix + KEY_EYE_TYPE, default.eyeType.name)!!)
            }.getOrDefault(default.eyeType),
            throatSpots = runCatching {
                ThroatSpotStyle.valueOf(prefs.getString(prefix + KEY_THROAT_SPOTS, default.throatSpots.name)!!)
            }.getOrDefault(default.throatSpots),
            bodyBuild = runCatching {
                BodyBuild.valueOf(prefs.getString(prefix + KEY_BODY_BUILD, BodyBuild.SLIM.name)!!)
            }.getOrDefault(BodyBuild.SLIM)
        )
    }

    private fun loadCareState(): BudgieCareState {
        val now = System.currentTimeMillis()
        val raw = BudgieCareState(
            name = prefs.getString(KEY_NAME, "Maviş") ?: "Maviş",
            companionName = prefs.getString(KEY_COMPANION_NAME, "Limon") ?: "Limon",
            hunger = prefs.getFloat(KEY_HUNGER, 0.85f),
            thirst = prefs.getFloat(KEY_THIRST, 0.85f),
            happiness = prefs.getFloat(KEY_HAPPINESS, 0.90f),
            energy = prefs.getFloat(KEY_ENERGY, 0.92f),
            lastUpdatedMs = prefs.getLong(KEY_LAST_UPDATED, now),
            napUntilMs = prefs.getLong(KEY_NAP_UNTIL, 0L),
            hiddenUntilMs = prefs.getLong(KEY_HIDDEN_UNTIL, 0L),
            sleepStartHour = prefs.getInt(KEY_SLEEP_START, 22),
            sleepEndHour = prefs.getInt(KEY_SLEEP_END, 7),
            daytimeNapsEnabled = prefs.getBoolean(KEY_DAY_NAPS, true),
            nightQuietMode = prefs.getBoolean(KEY_NIGHT_QUIET, true),
            careNotificationsEnabled = prefs.getBoolean(KEY_CARE_NOTIF, true),
            screenOffNotificationMode = runCatching {
                ScreenOffNotificationMode.valueOf(
                    prefs.getString(KEY_SCREEN_OFF_NOTIF, ScreenOffNotificationMode.ONLY_WHEN_HUNGRY.name)!!
                )
            }.getOrDefault(ScreenOffNotificationMode.ONLY_WHEN_HUNGRY),
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            companionEnabled = prefs.getBoolean(KEY_COMPANION_ENABLED, false),
            widgetTransparentBg = prefs.getBoolean(KEY_WIDGET_TRANSPARENT, false),
            soundVolume = prefs.getFloat(KEY_VOLUME, 1.0f),
            overlaySizeScale = prefs.getFloat(KEY_OVERLAY_SCALE, 1.0f),
            overlayX = prefs.getInt(KEY_OVERLAY_X, 60),
            overlayY = prefs.getInt(KEY_OVERLAY_Y, 360)
        )
        return BudgieSleepAndCareLogic.advanceVitals(raw, now)
    }

    private fun saveCareState(state: BudgieCareState) {
        prefs.edit()
            .putString(KEY_NAME, state.name)
            .putString(KEY_COMPANION_NAME, state.companionName)
            .putFloat(KEY_HUNGER, state.hunger)
            .putFloat(KEY_THIRST, state.thirst)
            .putFloat(KEY_HAPPINESS, state.happiness)
            .putFloat(KEY_ENERGY, state.energy)
            .putLong(KEY_LAST_UPDATED, state.lastUpdatedMs)
            .putLong(KEY_NAP_UNTIL, state.napUntilMs)
            .putLong(KEY_HIDDEN_UNTIL, state.hiddenUntilMs)
            .putInt(KEY_SLEEP_START, state.sleepStartHour)
            .putInt(KEY_SLEEP_END, state.sleepEndHour)
            .putBoolean(KEY_DAY_NAPS, state.daytimeNapsEnabled)
            .putBoolean(KEY_NIGHT_QUIET, state.nightQuietMode)
            .putBoolean(KEY_CARE_NOTIF, state.careNotificationsEnabled)
            .putString(KEY_SCREEN_OFF_NOTIF, state.screenOffNotificationMode.name)
            .putBoolean(KEY_SOUND_ENABLED, state.soundEnabled)
            .putBoolean(KEY_COMPANION_ENABLED, state.companionEnabled)
            .putBoolean(KEY_WIDGET_TRANSPARENT, state.widgetTransparentBg)
            .putFloat(KEY_VOLUME, state.soundVolume)
            .putFloat(KEY_OVERLAY_SCALE, state.overlaySizeScale)
            .putInt(KEY_OVERLAY_X, state.overlayX)
            .putInt(KEY_OVERLAY_Y, state.overlayY)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "muhabbet_kusum_prefs"

        private const val KEY_PRESET_ID = "preset_id"
        private const val KEY_HEAD_COLOR = "head_color"
        private const val KEY_UPPER_COLOR = "upper_color"
        private const val KEY_LOWER_COLOR = "lower_color"
        private const val KEY_WING_COLOR = "wing_color"
        private const val KEY_TAIL_COLOR = "tail_color"
        private const val KEY_CHEEK_COLOR = "cheek_color"
        private const val KEY_WING_PATTERN = "wing_pattern"
        private const val KEY_CERE_TYPE = "cere_type"
        private const val KEY_EYE_TYPE = "eye_type"
        private const val KEY_THROAT_SPOTS = "throat_spots"
        private const val KEY_BODY_BUILD = "body_build"

        private const val KEY_NAME = "bird_name"
        private const val KEY_COMPANION_NAME = "companion_bird_name"
        private const val KEY_HUNGER = "hunger"
        private const val KEY_THIRST = "thirst"
        private const val KEY_HAPPINESS = "happiness"
        private const val KEY_ENERGY = "energy"
        private const val KEY_LAST_UPDATED = "last_updated"
        private const val KEY_NAP_UNTIL = "nap_until"
        private const val KEY_HIDDEN_UNTIL = "hidden_until"
        private const val KEY_SLEEP_START = "sleep_start_hour"
        private const val KEY_SLEEP_END = "sleep_end_hour"
        private const val KEY_DAY_NAPS = "daytime_naps"
        private const val KEY_NIGHT_QUIET = "night_quiet"
        private const val KEY_CARE_NOTIF = "care_notif"
        private const val KEY_SCREEN_OFF_NOTIF = "screen_off_notif_mode"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_COMPANION_ENABLED = "companion_enabled"
        private const val KEY_WIDGET_TRANSPARENT = "widget_transparent_bg"
        private const val KEY_VOLUME = "sound_volume"
        private const val KEY_OVERLAY_SCALE = "overlay_scale"
        private const val KEY_OVERLAY_X = "overlay_x"
        private const val KEY_OVERLAY_Y = "overlay_y"

        @Volatile
        private var INSTANCE: BudgieRepository? = null

        fun getInstance(context: Context): BudgieRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BudgieRepository(context).also { INSTANCE = it }
            }
        }
    }
}
