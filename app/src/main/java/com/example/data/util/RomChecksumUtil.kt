package com.example.data.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.ArcadeCatalog
import com.example.data.model.ArcadeSystem
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.CRC32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ComputedRomInfo(
    val fileName: String,
    val title: String,
    val system: ArcadeSystem,
    val crc32: String,
    val sha1: String,
    val sha256: String,
    val sizeBytes: Long,
    val matchedCatalog: Boolean
)

interface RomHashCalculator {
    suspend fun inspectUri(context: Context, uri: Uri): Result<ComputedRomInfo>
}

object RomChecksumUtil : RomHashCalculator {

    override suspend fun inspectUri(context: Context, uri: Uri): Result<ComputedRomInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var fileName = "arcade_rom.zip"
                var reportedSize = 0L

                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex >= 0) {
                            fileName = cursor.getString(nameIndex) ?: fileName
                        }
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                            reportedSize = cursor.getLong(sizeIndex)
                        }
                    }
                }

                resolver.openInputStream(uri)?.use { input ->
                    inspectStream(
                        fileName = fileName,
                        reportedSize = reportedSize,
                        input = input
                    )
                } ?: error("Não foi possível ler o arquivo selecionado.")
            }
        }

    suspend fun inspectFile(file: File, overrideFileName: String? = null): Result<ComputedRomInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                file.inputStream().use { input ->
                    inspectStream(
                        fileName = overrideFileName?.takeIf { it.isNotBlank() } ?: file.name,
                        reportedSize = file.length(),
                        input = input
                    )
                }
            }
        }

    fun inspectStream(
        fileName: String,
        reportedSize: Long = 0L,
        input: InputStream
    ): ComputedRomInfo {
        val crc32 = CRC32()
        val sha1Digest = MessageDigest.getInstance("SHA-1")
        val sha256Digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)

        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            crc32.update(buffer, 0, read)
            sha1Digest.update(buffer, 0, read)
            sha256Digest.update(buffer, 0, read)
            totalBytes += read
        }

        val finalSize = if (totalBytes > 0L) totalBytes else reportedSize
        require(finalSize > 0L) { "Arquivo ROM vazio ou ilegível." }

        val crcHex = "%08X".format(crc32.value)
        val sha1Hex = sha1Digest.digest().joinToString("") { "%02x".format(it) }
        val sha256Hex = sha256Digest.digest().joinToString("") { "%02x".format(it) }

        val lowerName = fileName.lowercase()
        val catalogMatch = ArcadeCatalog.presets.firstOrNull { preset ->
            lowerName.contains(preset.romShortName.substringBefore('.')) ||
                crcHex.equals(preset.expectedCrcPrefix, ignoreCase = true)
        }

        val guessedSystem = catalogMatch?.system ?: when {
            lowerName.contains("kof") || lowerName.contains("garou") ||
                lowerName.contains("mslug") || lowerName.contains("samsh") ||
                lowerName.contains("neogeo") -> ArcadeSystem.NEOGEO
            lowerName.contains("sfiii") || lowerName.contains("jojo") ||
                lowerName.contains("redearth") || lowerName.contains("cps3") -> ArcadeSystem.CPS3
            lowerName.contains("ssf2") || lowerName.contains("mvsc") ||
                lowerName.contains("vsav") || lowerName.contains("sfa") ||
                lowerName.contains("cps2") -> ArcadeSystem.CPS2
            else -> ArcadeSystem.ARCADE
        }

        val displayTitle = catalogMatch?.title
            ?: fileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
                .replaceFirstChar { it.uppercase() }

        return ComputedRomInfo(
            fileName = fileName,
            title = displayTitle,
            system = guessedSystem,
            crc32 = crcHex,
            sha1 = sha1Hex,
            sha256 = sha256Hex,
            sizeBytes = finalSize,
            matchedCatalog = catalogMatch != null
        )
    }
}
