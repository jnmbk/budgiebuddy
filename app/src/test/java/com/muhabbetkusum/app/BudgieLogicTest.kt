package com.muhabbetkusum.app

import com.muhabbetkusum.app.audio.BudgieSoundType
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgieCatalog
import com.muhabbetkusum.app.model.MutationCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BudgieLogicTest {

    @Test
    fun nightSleepWindow_crossingMidnight_worksAccurately() {
        assertFalse(BudgieSleepAndCareLogic.isNightSleepHour(21, 22, 7))
        assertTrue(BudgieSleepAndCareLogic.isNightSleepHour(22, 22, 7))
        assertTrue(BudgieSleepAndCareLogic.isNightSleepHour(0, 22, 7))
        assertTrue(BudgieSleepAndCareLogic.isNightSleepHour(6, 22, 7))
        assertFalse(BudgieSleepAndCareLogic.isNightSleepHour(7, 22, 7))
        assertFalse(BudgieSleepAndCareLogic.isNightSleepHour(14, 22, 7))
    }

    @Test
    fun careVitals_decayGentlyAndRecoverOnFeedWaterPet() {
        val t0 = 1_700_000_000_000L
        val initial = BudgieCareState(
            hunger = 0.8f,
            thirst = 0.8f,
            happiness = 0.8f,
            energy = 0.8f,
            lastUpdatedMs = t0,
            sleepStartHour = 23,
            sleepEndHour = 23 // disable night sleep for deterministic awake test
        )
        val after4Hours = BudgieSleepAndCareLogic.advanceVitals(initial, t0 + 4 * 3_600_000L)
        assertTrue(after4Hours.hunger < initial.hunger)
        assertTrue(after4Hours.thirst < initial.thirst)
        assertTrue(after4Hours.hunger >= 0.10f)
        assertTrue(after4Hours.thirst >= 0.10f)

        val fed = BudgieSleepAndCareLogic.applyFeed(after4Hours, t0 + 4 * 3_600_000L)
        assertTrue(fed.hunger > after4Hours.hunger)

        val watered = BudgieSleepAndCareLogic.applyWater(fed, t0 + 4 * 3_600_000L)
        assertTrue(watered.thirst > fed.thirst)

        val petted = BudgieSleepAndCareLogic.applyPet(watered, t0 + 4 * 3_600_000L)
        assertTrue(petted.happiness >= watered.happiness)
    }

    @Test
    fun mutationCatalog_hasCompleteUniquePresetsAndRandomGenerator() {
        val presets = BudgieCatalog.presets
        assertTrue("Expected at least 20 authentic mutations", presets.size >= 20)
        assertEquals(presets.size, presets.map { it.id }.toSet().size)

        // Every non-ALL category has at least 2 authentic presets
        MutationCategory.entries
            .filter { it != MutationCategory.ALL }
            .forEach { cat ->
                assertTrue(
                    "Category $cat should have presets",
                    presets.count { it.category == cat } >= 2
                )
            }

        val rng = Random(42)
        repeat(20) {
            val randomBird = BudgieCatalog.randomRealistic(rng)
            assertEquals("custom", randomBird.presetId)
            assertTrue((randomBird.headColor ushr 24) == 0xFF)
            assertTrue((randomBird.wingColor ushr 24) == 0xFF)
            assertTrue((randomBird.tailColor ushr 24) == 0xFF)
        }
    }

    @Test
    fun behaviorEngine_nightSleepTucksHeadAndTapMurmursSoftly() {
        val played = mutableListOf<BudgieSoundType>()
        val engine = BudgieBehaviorEngine { played += it }
        engine.forceNightPreview = true

        val care = BudgieCareState()
        var pose = engine.step(0.05f, care)
        repeat(60) {
            pose = engine.step(0.05f, care)
        }
        assertEquals(BudgieBehavior.NIGHT_SLEEP, pose.behavior)
        assertTrue("Head should be tucked into feathers at night", pose.sleepTuckAmount > 0.75f)
        assertTrue("Bird should fluff warmly at night", pose.fluffAmount > 0.7f)

        val woke = engine.onTap(care)
        assertFalse(woke)
        assertTrue(played.contains(BudgieSoundType.SLEEPY_MURMUR))
    }

    @Test
    fun behaviorEngine_pettingTriggersBlissAndCheekFluff() {
        val played = mutableListOf<BudgieSoundType>()
        val engine = BudgieBehaviorEngine { played += it }
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)

        engine.onPetStroke(care)
        var pose = engine.step(0.05f, care)
        repeat(15) {
            engine.onPetStroke(care)
            pose = engine.step(0.05f, care)
        }
        assertEquals(BudgieBehavior.PETTING_BLISS, pose.behavior)
        assertTrue("Cheeks should fluff when petted", pose.cheekFluff > 0.6f)
        assertTrue("Eyes should close blissfully when petted", pose.drowsiness > 0.6f)
        assertTrue(played.contains(BudgieSoundType.PET_PURR))
    }
}
