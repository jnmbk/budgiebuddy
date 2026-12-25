package com.muhabbetkusum.app.engine

import com.muhabbetkusum.app.model.BudgieCareState
import java.util.Calendar

/**
 * Pure Kotlin sleep schedule and care simulation logic (fully unit-testable without Android runtime).
 */
object BudgieSleepAndCareLogic {

    /**
     * Returns true if [hourOfDay] (0..23) falls within the configured night sleep window.
     * Supports midnight-crossing windows (e.g., 22 -> 7) and same-day windows (e.g., 1 -> 8).
     */
    fun isNightSleepHour(hourOfDay: Int, sleepStartHour: Int, sleepEndHour: Int): Boolean {
        val h = ((hourOfDay % 24) + 24) % 24
        val start = ((sleepStartHour % 24) + 24) % 24
        val end = ((sleepEndHour % 24) + 24) % 24
        if (start == end) return false
        return if (start > end) {
            h >= start || h < end
        } else {
            h in start until end
        }
    }

    fun isNightSleepNow(state: BudgieCareState, nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return isNightSleepHour(cal.get(Calendar.HOUR_OF_DAY), state.sleepStartHour, state.sleepEndHour)
    }

    fun isDayNapActive(state: BudgieCareState, nowMs: Long = System.currentTimeMillis()): Boolean {
        return state.daytimeNapsEnabled && state.napUntilMs > nowMs && !isNightSleepNow(state, nowMs)
    }

    /**
     * Gently advances hunger, thirst, happiness, and energy based on elapsed real-world time.
     * Non-punishing: levels floor at 0.10 so the bird asks gently rather than suffering.
     */
    fun advanceVitals(state: BudgieCareState, nowMs: Long): BudgieCareState {
        val elapsedMs = (nowMs - state.lastUpdatedMs).coerceAtLeast(0L)
        if (elapsedMs < 30_000L) return state

        val hours = (elapsedMs / 3_600_000.0).toFloat().coerceAtMost(24f)
        val sleeping = isNightSleepNow(state, nowMs) || isDayNapActive(state, nowMs)

        val hungerDecay = if (sleeping) 0.03f * hours else 0.11f * hours
        val thirstDecay = if (sleeping) 0.035f * hours else 0.13f * hours
        val happinessDecay = if (sleeping) 0.01f * hours else 0.04f * hours
        val energyDelta = if (sleeping) +0.20f * hours else -0.055f * hours

        return state.copy(
            hunger = (state.hunger - hungerDecay).coerceIn(0.10f, 1.0f),
            thirst = (state.thirst - thirstDecay).coerceIn(0.10f, 1.0f),
            happiness = (state.happiness - happinessDecay).coerceIn(0.25f, 1.0f),
            energy = (state.energy + energyDelta).coerceIn(0.15f, 1.0f),
            lastUpdatedMs = nowMs
        )
    }

    fun applyFeed(state: BudgieCareState, nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        val updated = advanceVitals(state, nowMs)
        return updated.copy(
            hunger = (updated.hunger + 0.45f).coerceAtMost(1.0f),
            happiness = (updated.happiness + 0.10f).coerceAtMost(1.0f),
            napUntilMs = 0L,
            lastUpdatedMs = nowMs
        )
    }

    fun applyWater(state: BudgieCareState, nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        val updated = advanceVitals(state, nowMs)
        return updated.copy(
            thirst = (updated.thirst + 0.50f).coerceAtMost(1.0f),
            happiness = (updated.happiness + 0.08f).coerceAtMost(1.0f),
            napUntilMs = 0L,
            lastUpdatedMs = nowMs
        )
    }

    fun applyPet(state: BudgieCareState, nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        val updated = advanceVitals(state, nowMs)
        return updated.copy(
            happiness = (updated.happiness + 0.08f).coerceAtMost(1.0f),
            lastUpdatedMs = nowMs
        )
    }

    fun startDayNap(
        state: BudgieCareState,
        nowMs: Long = System.currentTimeMillis(),
        durationMinutes: Int = 15
    ): BudgieCareState {
        val updated = advanceVitals(state, nowMs)
        return updated.copy(
            napUntilMs = nowMs + durationMinutes * 60_000L,
            lastUpdatedMs = nowMs
        )
    }

    fun wakeFromNap(state: BudgieCareState, nowMs: Long = System.currentTimeMillis()): BudgieCareState {
        return state.copy(napUntilMs = 0L, lastUpdatedMs = nowMs)
    }

    /**
     * Evaluates whether a care notification should be sent given screen interactivity and night sleep.
     */
    fun shouldSendCareNotification(
        state: BudgieCareState,
        isScreenOn: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!state.careNotificationsEnabled) return false
        if (isNightSleepNow(state, nowMs)) return false
        if (!state.isHungry && !state.isThirsty) return false
        if (isScreenOn) return true

        return when (state.screenOffNotificationMode) {
            com.muhabbetkusum.app.model.ScreenOffNotificationMode.NEVER -> false
            com.muhabbetkusum.app.model.ScreenOffNotificationMode.ONLY_WHEN_HUNGRY -> state.isHungry
            com.muhabbetkusum.app.model.ScreenOffNotificationMode.ALWAYS -> true
        }
    }
}
