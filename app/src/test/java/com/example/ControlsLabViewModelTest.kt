package com.example

import android.view.KeyEvent
import com.example.data.firebase.ControlProfileDataSource
import com.example.data.model.ArcadeCommand
import com.example.data.model.ArcadeSystem
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.ControlProfile
import com.example.data.model.TouchButtonArrangement
import com.example.data.model.TouchStickType
import com.example.ui.viewmodel.ControlsLabViewModel
import com.example.ui.viewmodel.HardwareKeyOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ControlsLabViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `default mappings populate every arcade command`() {
        val viewModel = ControlsLabViewModel(FakeControlProfileDataSource(), "user_1")
        val mappings = viewModel.buttonMappings.value

        assertEquals(ArcadeCommand.entries.size, mappings.size)
        ArcadeCommand.entries.forEach { command ->
            assertEquals(command.defaultKeyCode, mappings[command])
        }
    }

    @Test
    fun `listening mode captures hardware key, swaps conflicts, and resolves commands`() {
        val viewModel = ControlsLabViewModel(FakeControlProfileDataSource(), "user_1")
        val originalLpKey = viewModel.buttonMappings.value[ArcadeCommand.LP]
        val originalHpKey = viewModel.buttonMappings.value[ArcadeCommand.HP]

        viewModel.startListeningForCommand(ArcadeCommand.LP)
        assertEquals(ArcadeCommand.LP, viewModel.listeningCommand.value)

        // Bind LP to HP's current key -> should capture for LP and swap old LP key onto HP
        val outcome = viewModel.onHardwareKeyDown(originalHpKey!!, "8BitDo M30")
        assertTrue(outcome is HardwareKeyOutcome.Captured)
        assertNull(viewModel.listeningCommand.value)
        assertEquals(originalHpKey, viewModel.buttonMappings.value[ArcadeCommand.LP])
        assertEquals(originalLpKey, viewModel.buttonMappings.value[ArcadeCommand.HP])
        assertEquals("8BitDo M30", viewModel.lastCapturedKey.value?.deviceName)

        // Pressing that physical key now triggers LP instead of HP
        val triggered = viewModel.onHardwareKeyDown(originalHpKey, "8BitDo M30")
        assertEquals(HardwareKeyOutcome.Triggered(ArcadeCommand.LP), triggered)
        assertEquals(ArcadeCommand.LP, viewModel.resolveCommandForKeyCode(originalHpKey))
    }

    @Test
    fun `resetMappingsToDefault restores initial arcade bindings`() {
        val viewModel = ControlsLabViewModel(FakeControlProfileDataSource(), "user_1")
        viewModel.assignHardwareKey(ArcadeCommand.LP, KeyEvent.KEYCODE_BUTTON_R2, "USB Stick")
        assertEquals(KeyEvent.KEYCODE_BUTTON_R2, viewModel.buttonMappings.value[ArcadeCommand.LP])

        viewModel.resetMappingsToDefault()
        assertEquals(ArcadeCommand.defaultMappings(), viewModel.buttonMappings.value)
        assertNull(viewModel.listeningCommand.value)
    }

    @Test
    fun `saveCurrentProfile persists buttonMappings and applyControlProfile restores settings`() = runTest {
        val fakeDataSource = FakeControlProfileDataSource()
        val viewModel = ControlsLabViewModel(fakeDataSource, "user_1")

        viewModel.setSelectedSystem(ArcadeSystem.CPS3)
        viewModel.setLayoutStyle(ControlLayoutStyle.CPS_6)
        viewModel.setButtonScale(1.2f)
        viewModel.setStickOpacity(0.75f)
        viewModel.setDeadzone(0.22f)
        viewModel.setHapticsEnabled(false)
        viewModel.assignHardwareKey(ArcadeCommand.LP, KeyEvent.KEYCODE_BUTTON_L2, "DualSense")

        viewModel.saveCurrentProfile("Tournament CPS3")

        val saved = fakeDataSource.savedCalls.single()
        assertEquals("Tournament CPS3", saved.name)
        assertEquals(ArcadeSystem.CPS3, saved.system)
        assertEquals(ControlLayoutStyle.CPS_6, saved.layoutStyle)
        assertEquals(KeyEvent.KEYCODE_BUTTON_L2, saved.buttonMappings[ArcadeCommand.LP.code])

        // Reset and then re-apply stored profile
        viewModel.resetMappingsToDefault()
        viewModel.setSelectedSystem(ArcadeSystem.NEOGEO)
        viewModel.applyControlProfile(
            ControlProfile(
                id = "prof_1",
                userId = "user_1",
                name = "Tournament CPS3",
                system = ArcadeSystem.CPS3.code,
                layoutStyle = ControlLayoutStyle.CPS_6.code,
                buttonScale = 1.2,
                stickOpacity = 0.75,
                deadzone = 0.22,
                hapticsEnabled = false,
                buttonMappings = mapOf(
                    ArcadeCommand.LP.code to KeyEvent.KEYCODE_BUTTON_L2.toLong()
                )
            )
        )

        assertEquals(ArcadeSystem.CPS3, viewModel.selectedSystem.value)
        assertEquals(ControlLayoutStyle.CPS_6, viewModel.layoutStyle.value)
        assertEquals(1.2f, viewModel.buttonScale.value, 0.01f)
        assertEquals(0.75f, viewModel.stickOpacity.value, 0.01f)
        assertEquals(0.22f, viewModel.deadzone.value, 0.01f)
        assertEquals(false, viewModel.hapticsEnabled.value)
        assertEquals(KeyEvent.KEYCODE_BUTTON_L2, viewModel.buttonMappings.value[ArcadeCommand.LP])
    }

    @Test
    fun `guest mode saves and deletes control profiles locally in memory`() = runTest {
        val fakeDataSource = FakeControlProfileDataSource()
        val viewModel = ControlsLabViewModel(fakeDataSource, "")
        val collectJob = backgroundScope.launch(testDispatcher) {
            viewModel.controlProfilesState.collect {}
        }

        viewModel.saveCurrentProfile("Local Touch Test")
        val afterSave = viewModel.controlProfilesState.value as com.example.data.model.UiState.Success
        assertEquals(1, afterSave.data.size)
        assertEquals("Local Touch Test", afterSave.data.first().name)
        assertTrue(fakeDataSource.savedCalls.isEmpty())

        viewModel.deleteProfile(afterSave.data.first().id)
        val afterDelete = viewModel.controlProfilesState.value as com.example.data.model.UiState.Success
        assertTrue(afterDelete.data.isEmpty())
        collectJob.cancel()
    }

    @Test
    fun `touch control supports 3 stick options and full layout customization`() {
        val viewModel = ControlsLabViewModel(FakeControlProfileDataSource(), "user_1")

        assertEquals(3, TouchStickType.entries.size)
        assertEquals(TouchStickType.SANWA_OCTAGONAL, viewModel.touchConfig.value.stickType)

        viewModel.setTouchStickType(TouchStickType.DPAD_CROSS)
        assertEquals(TouchStickType.DPAD_CROSS, viewModel.touchConfig.value.stickType)

        viewModel.setTouchStickType(TouchStickType.FLOATING_ANALOG)
        assertEquals(TouchStickType.FLOATING_ANALOG, viewModel.touchConfig.value.stickType)
        assertTrue(viewModel.touchConfig.value.dynamicStick)

        viewModel.setButtonArrangement(TouchButtonArrangement.DIAMOND)
        viewModel.setStickScale(1.25f)
        viewModel.setButtonSpacingDp(16f)
        viewModel.setSwapSides(true)
        viewModel.setShowUtilityButtons(false)
        viewModel.nudgeStickOffset(24f, -12f)
        viewModel.nudgeButtonsOffset(-18f, 10f)

        val cfg = viewModel.touchConfig.value
        assertEquals(TouchButtonArrangement.DIAMOND, cfg.buttonArrangement)
        assertEquals(1.25f, cfg.stickScale, 0.01f)
        assertEquals(16f, cfg.buttonSpacingDp, 0.01f)
        assertTrue(cfg.swapSides)
        assertEquals(false, cfg.showUtilityButtons)
        assertEquals(24f, cfg.stickOffsetX, 0.01f)
        assertEquals(-12f, cfg.stickOffsetY, 0.01f)
        assertEquals(-18f, cfg.buttonsOffsetX, 0.01f)
        assertEquals(10f, cfg.buttonsOffsetY, 0.01f)

        viewModel.resetTouchPositions()
        assertEquals(0f, viewModel.touchConfig.value.stickOffsetX, 0.01f)
        assertEquals(0f, viewModel.touchConfig.value.buttonsOffsetY, 0.01f)

        viewModel.resetTouchConfigToDefault()
        assertEquals(TouchStickType.SANWA_OCTAGONAL, viewModel.touchConfig.value.stickType)
        assertEquals(TouchButtonArrangement.CURVED_ARCADE, viewModel.touchConfig.value.buttonArrangement)
    }

    private data class SavedProfileCall(
        val name: String,
        val system: ArcadeSystem,
        val layoutStyle: ControlLayoutStyle,
        val buttonScale: Double,
        val stickOpacity: Double,
        val deadzone: Double,
        val hapticsEnabled: Boolean,
        val buttonMappings: Map<String, Int>
    )

    private class FakeControlProfileDataSource : ControlProfileDataSource {
        private val profiles = MutableStateFlow<List<ControlProfile>>(emptyList())
        val savedCalls = mutableListOf<SavedProfileCall>()

        override fun observeControlProfiles(userId: String): Flow<List<ControlProfile>> = profiles

        override suspend fun saveControlProfile(
            name: String,
            system: ArcadeSystem,
            layoutStyle: ControlLayoutStyle,
            buttonScale: Double,
            stickOpacity: Double,
            deadzone: Double,
            hapticsEnabled: Boolean,
            buttonMappings: Map<String, Int>
        ): Result<Unit> {
            savedCalls += SavedProfileCall(
                name, system, layoutStyle, buttonScale, stickOpacity, deadzone, hapticsEnabled, buttonMappings
            )
            return Result.success(Unit)
        }

        override suspend fun deleteControlProfile(profileId: String): Result<Unit> = Result.success(Unit)
    }
}
