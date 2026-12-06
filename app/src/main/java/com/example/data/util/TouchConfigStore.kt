package com.example.data.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.TouchButtonArrangement
import com.example.data.model.TouchControlConfig
import com.example.data.model.TouchStickType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.touchControlDataStore by preferencesDataStore(name = "touch_control_prefs")

data class PersistedTouchState(
    val layoutStyle: ControlLayoutStyle = ControlLayoutStyle.NEOGEO_4,
    val touchConfig: TouchControlConfig = TouchControlConfig()
)

object TouchConfigStore {
    private val KEY_LAYOUT_STYLE = stringPreferencesKey("layout_style")
    private val KEY_STICK_TYPE = stringPreferencesKey("stick_type")
    private val KEY_ARRANGEMENT = stringPreferencesKey("button_arrangement")
    private val KEY_STICK_SCALE = floatPreferencesKey("stick_scale")
    private val KEY_BUTTON_SCALE = floatPreferencesKey("button_scale")
    private val KEY_BUTTON_SPACING = floatPreferencesKey("button_spacing_dp")
    private val KEY_OPACITY = floatPreferencesKey("stick_opacity")
    private val KEY_DEADZONE = floatPreferencesKey("deadzone")
    private val KEY_DYNAMIC_STICK = booleanPreferencesKey("dynamic_stick")
    private val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
    private val KEY_SHOW_UTILITY = booleanPreferencesKey("show_utility_buttons")
    private val KEY_SWAP_SIDES = booleanPreferencesKey("swap_sides")
    private val KEY_STICK_OFFSET_X = floatPreferencesKey("stick_offset_x")
    private val KEY_STICK_OFFSET_Y = floatPreferencesKey("stick_offset_y")
    private val KEY_BUTTONS_OFFSET_X = floatPreferencesKey("buttons_offset_x")
    private val KEY_BUTTONS_OFFSET_Y = floatPreferencesKey("buttons_offset_y")

    fun observe(context: Context): Flow<PersistedTouchState> {
        val appContext = context.applicationContext
        return appContext.touchControlDataStore.data.map { prefs ->
            PersistedTouchState(
                layoutStyle = ControlLayoutStyle.fromRaw(
                    prefs[KEY_LAYOUT_STYLE] ?: ControlLayoutStyle.NEOGEO_4.code
                ),
                touchConfig = TouchControlConfig(
                    stickType = TouchStickType.fromRaw(
                        prefs[KEY_STICK_TYPE] ?: TouchStickType.SANWA_OCTAGONAL.code
                    ),
                    buttonArrangement = TouchButtonArrangement.fromRaw(
                        prefs[KEY_ARRANGEMENT] ?: TouchButtonArrangement.CURVED_ARCADE.code
                    ),
                    stickScale = (prefs[KEY_STICK_SCALE] ?: 1.0f).coerceIn(0.75f, 1.40f),
                    buttonScale = (prefs[KEY_BUTTON_SCALE] ?: 1.0f).coerceIn(0.75f, 1.40f),
                    buttonSpacingDp = (prefs[KEY_BUTTON_SPACING] ?: 10f).coerceIn(4f, 20f),
                    stickOpacity = (prefs[KEY_OPACITY] ?: 0.85f).coerceIn(0.25f, 1.0f),
                    deadzone = (prefs[KEY_DEADZONE] ?: 0.16f).coerceIn(0.05f, 0.40f),
                    dynamicStick = prefs[KEY_DYNAMIC_STICK] ?: true,
                    hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
                    showUtilityButtons = prefs[KEY_SHOW_UTILITY] ?: true,
                    swapSides = prefs[KEY_SWAP_SIDES] ?: false,
                    stickOffsetX = (prefs[KEY_STICK_OFFSET_X] ?: 0f).coerceIn(-160f, 160f),
                    stickOffsetY = (prefs[KEY_STICK_OFFSET_Y] ?: 0f).coerceIn(-160f, 160f),
                    buttonsOffsetX = (prefs[KEY_BUTTONS_OFFSET_X] ?: 0f).coerceIn(-160f, 160f),
                    buttonsOffsetY = (prefs[KEY_BUTTONS_OFFSET_Y] ?: 0f).coerceIn(-160f, 160f)
                )
            )
        }
    }

    suspend fun save(
        context: Context,
        layoutStyle: ControlLayoutStyle,
        config: TouchControlConfig
    ) {
        val appContext = context.applicationContext
        appContext.touchControlDataStore.edit { prefs ->
            prefs[KEY_LAYOUT_STYLE] = layoutStyle.code
            prefs[KEY_STICK_TYPE] = config.stickType.code
            prefs[KEY_ARRANGEMENT] = config.buttonArrangement.code
            prefs[KEY_STICK_SCALE] = config.stickScale.coerceIn(0.75f, 1.40f)
            prefs[KEY_BUTTON_SCALE] = config.buttonScale.coerceIn(0.75f, 1.40f)
            prefs[KEY_BUTTON_SPACING] = config.buttonSpacingDp.coerceIn(4f, 20f)
            prefs[KEY_OPACITY] = config.stickOpacity.coerceIn(0.25f, 1.0f)
            prefs[KEY_DEADZONE] = config.deadzone.coerceIn(0.05f, 0.40f)
            prefs[KEY_DYNAMIC_STICK] = config.dynamicStick
            prefs[KEY_HAPTICS] = config.hapticsEnabled
            prefs[KEY_SHOW_UTILITY] = config.showUtilityButtons
            prefs[KEY_SWAP_SIDES] = config.swapSides
            prefs[KEY_STICK_OFFSET_X] = config.stickOffsetX.coerceIn(-160f, 160f)
            prefs[KEY_STICK_OFFSET_Y] = config.stickOffsetY.coerceIn(-160f, 160f)
            prefs[KEY_BUTTONS_OFFSET_X] = config.buttonsOffsetX.coerceIn(-160f, 160f)
            prefs[KEY_BUTTONS_OFFSET_Y] = config.buttonsOffsetY.coerceIn(-160f, 160f)
        }
    }
}
