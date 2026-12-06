package com.example.data.firebase

import com.example.data.model.ArcadeSystem
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.ControlProfile
import kotlinx.coroutines.flow.Flow

interface ControlProfileDataSource {
    fun observeControlProfiles(userId: String): Flow<List<ControlProfile>>

    suspend fun saveControlProfile(
        name: String,
        system: ArcadeSystem,
        layoutStyle: ControlLayoutStyle,
        buttonScale: Double,
        stickOpacity: Double,
        deadzone: Double,
        hapticsEnabled: Boolean,
        buttonMappings: Map<String, Int> = emptyMap()
    ): Result<Unit>

    suspend fun deleteControlProfile(profileId: String): Result<Unit>
}
