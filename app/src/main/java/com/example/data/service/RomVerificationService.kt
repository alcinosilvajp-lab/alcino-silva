package com.example.data.service

import android.content.Context
import android.net.Uri
import com.example.data.firebase.AllowedRomDataSource
import com.example.data.model.AllowedRomEntry
import com.example.data.model.ArcadeSystem
import com.example.data.model.RomVerificationFailureReason
import com.example.data.model.RomVerificationResult
import com.example.data.util.ComputedRomInfo
import com.example.data.util.RomChecksumUtil
import com.example.data.util.RomHashCalculator
import kotlinx.coroutines.CancellationException

class RomVerificationService(
    private val allowedRomDataSource: AllowedRomDataSource,
    private val hashCalculator: RomHashCalculator = RomChecksumUtil
) {
    suspend fun verifySelectedRom(context: Context, uri: Uri): Result<RomVerificationResult> {
        val computed = hashCalculator.inspectUri(context.applicationContext, uri)
            .getOrElse { error ->
                if (error is CancellationException) throw error
                return Result.failure(error)
            }
        return verifyComputedRom(computed)
    }

    suspend fun verifyComputedRom(computed: ComputedRomInfo): Result<RomVerificationResult> {
        val normalizedHash = computed.sha256.trim().lowercase()
        if (!SHA256_REGEX.matches(normalizedHash)) {
            return Result.failure(IllegalArgumentException("Hash SHA-256 inválido."))
        }

        val allowlistResult = allowedRomDataSource.findAllowedRomBySha256(normalizedHash)
        val allowedRom = allowlistResult.getOrElse { error ->
            if (error is CancellationException) throw error
            return Result.failure(error)
        }

        return Result.success(evaluateMatch(computed, normalizedHash, allowedRom))
    }

    private fun evaluateMatch(
        computed: ComputedRomInfo,
        normalizedHash: String,
        allowedRom: AllowedRomEntry?
    ): RomVerificationResult {
        if (allowedRom == null || !allowedRom.sha256.equals(normalizedHash, ignoreCase = true)) {
            return RomVerificationResult.Rejected(
                fileName = computed.fileName,
                title = computed.title,
                system = computed.system,
                sha256 = normalizedHash,
                sha1 = computed.sha1,
                crc32 = computed.crc32,
                sizeBytes = computed.sizeBytes,
                reason = RomVerificationFailureReason.NOT_IN_ALLOWLIST,
                matchedEntry = null
            )
        }

        if (!allowedRom.enabled) {
            return RomVerificationResult.Rejected(
                fileName = computed.fileName,
                title = allowedRom.title.ifBlank { computed.title },
                system = ArcadeSystem.fromRaw(allowedRom.system),
                sha256 = normalizedHash,
                sha1 = computed.sha1,
                crc32 = computed.crc32,
                sizeBytes = computed.sizeBytes,
                reason = RomVerificationFailureReason.DISABLED_IN_ALLOWLIST,
                matchedEntry = allowedRom
            )
        }

        if (allowedRom.expectedSizeBytes > 0L && computed.sizeBytes != allowedRom.expectedSizeBytes) {
            return RomVerificationResult.Rejected(
                fileName = computed.fileName,
                title = allowedRom.title.ifBlank { computed.title },
                system = ArcadeSystem.fromRaw(allowedRom.system),
                sha256 = normalizedHash,
                sha1 = computed.sha1,
                crc32 = computed.crc32,
                sizeBytes = computed.sizeBytes,
                reason = RomVerificationFailureReason.SIZE_MISMATCH,
                matchedEntry = allowedRom
            )
        }

        val verifiedTitle = allowedRom.title.ifBlank { computed.title }
        val verifiedSystem = ArcadeSystem.fromRaw(allowedRom.system)
        return RomVerificationResult.Verified(
            fileName = computed.fileName,
            title = verifiedTitle,
            system = verifiedSystem,
            sha256 = normalizedHash,
            sha1 = computed.sha1,
            crc32 = computed.crc32,
            sizeBytes = computed.sizeBytes,
            allowedRom = allowedRom
        )
    }

    private companion object {
        val SHA256_REGEX = Regex("^[a-f0-9]{64}$")
    }
}
