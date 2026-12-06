package com.example.data.service

import android.content.Context
import android.net.Uri
import com.example.data.model.RemoteRomCatalogItem
import com.example.data.model.RomDownloadOutcome
import com.example.data.util.RomCatalogManifestParser
import com.example.data.util.RomChecksumUtil
import com.example.data.util.RomStorageRouter
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class RomDownloadService(
    private val verificationService: RomVerificationService,
    private val okHttpClient: OkHttpClient = defaultClient()
) {
    suspend fun fetchManifestFromUrl(url: String): Result<List<RemoteRomCatalogItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = url.trim()
                require(trimmed.startsWith("https://", ignoreCase = true)) {
                    "Use uma URL HTTPS válida para o manifesto JSON."
                }
                val request = Request.Builder()
                    .url(trimmed)
                    .header("Accept", "application/json")
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    require(response.isSuccessful) {
                        "Falha ao buscar JSON (HTTP ${response.code})."
                    }
                    val body = response.body ?: error("Resposta vazia do servidor.")
                    val contentLength = body.contentLength()
                    require(contentLength <= MAX_MANIFEST_BYTES) {
                        "Manifesto JSON excede o limite de 10 MB."
                    }
                    val text = body.string()
                    require(text.toByteArray().size <= MAX_MANIFEST_BYTES) {
                        "Manifesto JSON excede o limite de 10 MB."
                    }
                    RomCatalogManifestParser.parse(text)
                }
            }.onFailure { if (it is CancellationException) throw it }
        }

    suspend fun fetchManifestFromUri(
        context: Context,
        uri: Uri
    ): Result<List<RemoteRomCatalogItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                require(bytes.size <= MAX_MANIFEST_BYTES) {
                    "Manifesto JSON excede o limite de 10 MB."
                }
                bytes.toString(Charsets.UTF_8)
            } ?: error("Não foi possível abrir o arquivo JSON selecionado.")
            RomCatalogManifestParser.parse(text)
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun downloadAndRouteRom(
        context: Context,
        item: RemoteRomCatalogItem,
        verifyCloudAllowlist: Boolean = true,
        onProgress: (Float?) -> Unit = {}
    ): Result<RomDownloadOutcome> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val tempDir = File(appContext.cacheDir, "rom_downloads").apply { mkdirs() }
        val tempFile = File(tempDir, "dl_${System.currentTimeMillis()}_${item.fileName}")

        try {
            require(item.downloadUrl.startsWith("https://", ignoreCase = true)) {
                "URL de download deve usar HTTPS."
            }

            val request = Request.Builder().url(item.downloadUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                require(response.isSuccessful) {
                    "Erro ao baixar ${item.fileName} (HTTP ${response.code})."
                }
                val body = response.body ?: error("Arquivo vazio retornado pelo servidor.")
                val totalBytes = body.contentLength()
                var downloaded = 0L

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            } else {
                                onProgress(null)
                            }
                        }
                    }
                }
            }

            val computed = RomChecksumUtil.inspectFile(tempFile, item.fileName).getOrThrow()

            if (item.expectedSha256.isNotBlank() &&
                !computed.sha256.equals(item.expectedSha256, ignoreCase = true)
            ) {
                error("Integridade falhou: SHA-256 baixado diverge do esperado no manifesto JSON.")
            }

            val verificationResult = if (verifyCloudAllowlist) {
                verificationService.verifyComputedRom(computed).getOrThrow()
            } else {
                null
            }

            val routedFile = RomStorageRouter.routeFileToSystemFolder(
                context = appContext,
                sourceFile = tempFile,
                fileName = item.fileName,
                systemFolder = item.targetFolder
            ).getOrThrow()

            Result.success(
                RomDownloadOutcome(
                    item = item,
                    computed = computed,
                    verificationResult = verificationResult,
                    routedFile = routedFile
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private companion object {
        const val MAX_MANIFEST_BYTES = 10 * 1024 * 1024

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
