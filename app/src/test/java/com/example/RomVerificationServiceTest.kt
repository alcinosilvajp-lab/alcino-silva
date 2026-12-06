package com.example

import com.example.data.firebase.AllowedRomDataSource
import com.example.data.model.AllowedRomEntry
import com.example.data.model.ArcadeSystem
import com.example.data.model.RomVerificationFailureReason
import com.example.data.model.RomVerificationResult
import com.example.data.service.RomVerificationService
import com.example.data.util.RomChecksumUtil
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RomVerificationServiceTest {

    @Test
    fun `inspectStream calculates exact sha256 and verifies matching allowlist entry`() = runTest {
        val sampleBytes = "ARCADE_KOF98_ROM_PAYLOAD".toByteArray()
        val expectedSha256 = MessageDigest.getInstance("SHA-256")
            .digest(sampleBytes)
            .joinToString("") { "%02x".format(it) }

        val computed = RomChecksumUtil.inspectStream(
            fileName = "kof98.zip",
            reportedSize = sampleBytes.size.toLong(),
            input = ByteArrayInputStream(sampleBytes)
        )
        assertEquals(expectedSha256, computed.sha256)

        val fakeDataSource = FakeAllowedRomDataSource(
            mapOf(
                expectedSha256 to AllowedRomEntry(
                    id = expectedSha256,
                    title = "The King of Fighters '98",
                    fileName = "kof98.zip",
                    system = ArcadeSystem.NEOGEO.code,
                    sha256 = expectedSha256,
                    expectedSizeBytes = sampleBytes.size.toLong(),
                    recommendedRollback = 2L,
                    enabled = true
                )
            )
        )
        val service = RomVerificationService(fakeDataSource)

        val result = service.verifyComputedRom(computed).getOrThrow()
        assertTrue(result is RomVerificationResult.Verified)
        val verified = result as RomVerificationResult.Verified
        assertEquals("The King of Fighters '98", verified.title)
        assertEquals(ArcadeSystem.NEOGEO, verified.system)
        assertEquals(expectedSha256, verified.sha256)
    }

    @Test
    fun `verifyComputedRom rejects rom missing from firestore allowlist`() = runTest {
        val sampleBytes = "TAMPERED_ROM_BYTES".toByteArray()
        val computed = RomChecksumUtil.inspectStream(
            fileName = "kof98_hack.zip",
            reportedSize = sampleBytes.size.toLong(),
            input = ByteArrayInputStream(sampleBytes)
        )

        val service = RomVerificationService(FakeAllowedRomDataSource(emptyMap()))
        val result = service.verifyComputedRom(computed).getOrThrow()

        assertTrue(result is RomVerificationResult.Rejected)
        val rejected = result as RomVerificationResult.Rejected
        assertEquals(RomVerificationFailureReason.NOT_IN_ALLOWLIST, rejected.reason)
    }

    @Test
    fun `verifyComputedRom rejects rom with size mismatch or disabled allowlist flag`() = runTest {
        val sampleBytes = "SF3_3RD_STRIKE_BYTES".toByteArray()
        val computed = RomChecksumUtil.inspectStream(
            fileName = "sfiii3n.zip",
            reportedSize = sampleBytes.size.toLong(),
            input = ByteArrayInputStream(sampleBytes)
        )

        val mismatchService = RomVerificationService(
            FakeAllowedRomDataSource(
                mapOf(
                    computed.sha256 to AllowedRomEntry(
                        id = computed.sha256,
                        title = "Street Fighter III: 3rd Strike",
                        fileName = "sfiii3n.zip",
                        system = ArcadeSystem.CPS3.code,
                        sha256 = computed.sha256,
                        expectedSizeBytes = sampleBytes.size.toLong() + 1024L,
                        enabled = true
                    )
                )
            )
        )
        val mismatchResult = mismatchService.verifyComputedRom(computed).getOrThrow() as RomVerificationResult.Rejected
        assertEquals(RomVerificationFailureReason.SIZE_MISMATCH, mismatchResult.reason)

        val disabledService = RomVerificationService(
            FakeAllowedRomDataSource(
                mapOf(
                    computed.sha256 to AllowedRomEntry(
                        id = computed.sha256,
                        title = "Street Fighter III: 3rd Strike",
                        fileName = "sfiii3n.zip",
                        system = ArcadeSystem.CPS3.code,
                        sha256 = computed.sha256,
                        expectedSizeBytes = sampleBytes.size.toLong(),
                        enabled = false
                    )
                )
            )
        )
        val disabledResult = disabledService.verifyComputedRom(computed).getOrThrow() as RomVerificationResult.Rejected
        assertEquals(RomVerificationFailureReason.DISABLED_IN_ALLOWLIST, disabledResult.reason)
    }

    private class FakeAllowedRomDataSource(
        private val entries: Map<String, AllowedRomEntry>
    ) : AllowedRomDataSource {
        override fun observeAllowedRoms(): Flow<List<AllowedRomEntry>> =
            MutableStateFlow(entries.values.filter { it.enabled })

        override suspend fun findAllowedRomBySha256(sha256: String): Result<AllowedRomEntry?> =
            Result.success(entries[sha256])
    }
}
