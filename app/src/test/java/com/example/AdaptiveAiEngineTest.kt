package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.ArcadeCommand
import com.example.ui.arena.AdaptiveAiControlPanel
import com.example.ui.arena.AdaptiveAiEngine
import com.example.ui.arena.AiTrainingMode
import com.example.ui.arena.FighterAction
import com.example.ui.arena.FighterState
import com.example.ui.theme.ArcadePulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdaptiveAiEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `adaptive nightmare counters airborne jump-in with invincible anti-air DP`() {
        var state = AdaptiveAiEngine.createInitialState(mode = AiTrainingMode.ADAPTIVE_NIGHTMARE)
        state = state.copy(
            player = FighterState(x = 0.52f, y = 0.56f, velY = -0.02f, facingRight = true),
            ai = FighterState(x = 0.72f, facingRight = false)
        )

        val reacted = AdaptiveAiEngine.applyPlayerInput(
            state = state,
            command = ArcadeCommand.HP,
            currentDirectionNumpad = 9,
            recentDirections = listOf(6, 9)
        )

        assertEquals(FighterAction.SPECIAL_DP, reacted.ai.action)
        assertTrue(reacted.ai.isInvincible)
        assertEquals(1, reacted.habits.jumpInAttempts)
        assertTrue(reacted.habits.totalAiCounters >= 1)
    }

    @Test
    fun `adaptive nightmare counters fireball spam with super max or invincible roll`() {
        var state = AdaptiveAiEngine.createInitialState(mode = AiTrainingMode.ADAPTIVE_NIGHTMARE)
        state = state.copy(
            player = FighterState(x = 0.22f, facingRight = true),
            ai = FighterState(x = 0.74f, facingRight = false, powerGauge = 150)
        )

        // First fireball builds profile
        state = AdaptiveAiEngine.applyPlayerInput(
            state = state,
            command = ArcadeCommand.LP,
            currentDirectionNumpad = 6,
            recentDirections = listOf(2, 3, 6)
        )
        assertEquals(1, state.habits.projectileAttempts)

        // Advance past cooldown and throw a second fireball
        repeat(24) {
            state = AdaptiveAiEngine.stepFrame(state, 5)
        }
        val countered = AdaptiveAiEngine.applyPlayerInput(
            state = state.copy(ai = state.ai.copy(action = FighterAction.IDLE, actionFramesLeft = 0)),
            command = ArcadeCommand.LP,
            currentDirectionNumpad = 6,
            recentDirections = listOf(2, 3, 6)
        )

        assertTrue(
            countered.ai.action == FighterAction.SUPER_MAX ||
                countered.ai.action == FighterAction.ROLL_EVADE
        )
        assertTrue(countered.habits.projectileAttempts >= 2)
        assertTrue(countered.habits.totalAiCounters >= 1)
    }

    @Test
    fun `repeated close pattern triggers perfect parry and ramps adaptation`() {
        var state = AdaptiveAiEngine.createInitialState(mode = AiTrainingMode.ADAPTIVE_NIGHTMARE)
        state = state.copy(
            player = FighterState(x = 0.56f, facingRight = true),
            ai = FighterState(x = 0.72f, facingRight = false)
        )
        val initialAdapt = state.habits.adaptationScore

        state = AdaptiveAiEngine.applyPlayerInput(state, ArcadeCommand.LP, 5, emptyList())
        val afterSecond = AdaptiveAiEngine.applyPlayerInput(
            state = state.copy(
                player = state.player.copy(action = FighterAction.IDLE, actionFramesLeft = 0),
                ai = state.ai.copy(action = FighterAction.IDLE, actionFramesLeft = 0)
            ),
            command = ArcadeCommand.LP,
            currentDirectionNumpad = 5,
            recentDirections = emptyList()
        )

        assertEquals(FighterAction.PARRY, afterSecond.ai.action)
        assertTrue(afterSecond.habits.repeatedPatternStreak >= 1)
        assertTrue(afterSecond.habits.adaptationScore > initialAdapt)
    }

    @Test
    fun `impossible lock pins adaptation to 100 percent and resetMemory restores defaults`() {
        val base = AdaptiveAiEngine.createInitialState()
        val locked = AdaptiveAiEngine.toggleImpossibleLock(base, true)
        assertTrue(locked.habits.impossibleLock)
        assertEquals(1.0f, locked.habits.effectiveAdaptation, 0.001f)

        val withHabits = locked.copy(
            habits = locked.habits.copy(jumpInAttempts = 7, totalAiCounters = 12)
        )
        val reset = AdaptiveAiEngine.resetMemory(withHabits)
        assertFalse(reset.habits.impossibleLock)
        assertEquals(0, reset.habits.jumpInAttempts)
        assertEquals(0, reset.habits.totalAiCounters)
        assertEquals(0.68f, reset.habits.adaptationScore, 0.001f)
    }

    @Test
    fun `passive dummy mode allows free combo hits without counter`() {
        var state = AdaptiveAiEngine.createInitialState(mode = AiTrainingMode.PASSIVE_DUMMY)
        state = state.copy(
            player = FighterState(x = 0.62f, facingRight = true),
            ai = FighterState(x = 0.72f, facingRight = false)
        )
        state = AdaptiveAiEngine.applyPlayerInput(state, ArcadeCommand.HP, 5, emptyList())
        repeat(6) {
            state = AdaptiveAiEngine.stepFrame(state, 5)
        }

        assertTrue(state.ai.hp < FighterState.MAX_HP)
        assertEquals(0, state.habits.totalAiCounters)
    }

    @Test
    fun `adaptiveAiControlPanel switches modes and toggles impossible lock`() {
        var selectedMode: AiTrainingMode? = null
        var toggledImpossible: Boolean? = null
        var resetClicked = false

        composeTestRule.setContent {
            ArcadePulseTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdaptiveAiControlPanel(
                        matchState = AdaptiveAiEngine.createInitialState(),
                        onSelectMode = { selectedMode = it },
                        onToggleImpossibleLock = { toggledImpossible = it },
                        onResetMemory = { resetClicked = true }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_mode_chip_passive_dummy")
            .performScrollTo()
            .performClick()
        assertEquals(AiTrainingMode.PASSIVE_DUMMY, selectedMode)

        composeTestRule.onNodeWithTag("toggle_impossible_ai_button")
            .performScrollTo()
            .performClick()
        assertEquals(true, toggledImpossible)

        composeTestRule.onNodeWithTag("reset_ai_memory_button")
            .performScrollTo()
            .performClick()
        assertTrue(resetClicked)
    }
}
