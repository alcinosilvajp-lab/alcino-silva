package com.example.data.firebase

import com.example.data.model.AllowedRomEntry
import kotlinx.coroutines.flow.Flow

interface AllowedRomDataSource {
    fun observeAllowedRoms(): Flow<List<AllowedRomEntry>>
    suspend fun findAllowedRomBySha256(sha256: String): Result<AllowedRomEntry?>
}
