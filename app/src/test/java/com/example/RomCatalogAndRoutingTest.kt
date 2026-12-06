package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.AllowedRomDataSource
import com.example.data.model.AllowedRomEntry
import com.example.data.model.ArcadeSystem
import com.example.data.model.InstalledEmulatorApp
import com.example.data.model.LocalFolderRom
import com.example.data.model.RomDownloadUiState
import com.example.data.model.RomFolderConfig
import com.example.data.model.RomVerificationResult
import com.example.data.model.UiState
import com.example.data.service.RomDownloadService
import com.example.data.service.RomVerificationService
import com.example.data.util.EmulatorLauncher
import com.example.data.util.RomCatalogManifestParser
import com.example.data.util.RomStorageRouter
import com.example.ui.components.EmulatorNotFoundDialog
import com.example.ui.components.LocalFolderRomsCard
import com.example.ui.components.QUICK_ROM_JSON_URL
import com.example.ui.components.RomJsonCatalogCard
import com.example.ui.theme.ArcadePulseTheme
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
class RomCatalogAndRoutingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `parser supports array and dictionary manifests and sanitizes filenames and folders`() {
        val arrayJson = """
            {
              "roms": [
                {
                  "id": "homebrew_kof",
                  "title": "Homebrew Neo Fight",
                  "system": "fbneo",
                  "fileName": "../../kof_homebrew.zip",
                  "downloadUrl": "https://example.com/roms/kof_homebrew.zip"
                },
                {
                  "id": "insecure",
                  "title": "Blocked HTTP",
                  "system": "cps2",
                  "downloadUrl": "http://insecure.example.com/bad.zip"
                }
              ]
            }
        """.trimIndent()

        val parsedArray = RomCatalogManifestParser.parse(arrayJson)
        assertEquals(1, parsedArray.size)
        assertEquals("kof_homebrew.zip", parsedArray[0].fileName)
        assertEquals(ArcadeSystem.NEOGEO, parsedArray[0].system)
        assertEquals("neogeo", parsedArray[0].targetFolder)

        val dictJson = """
            {
              "sfiii_demo": {
                "title": "CPS3 Demo",
                "system": "cps3",
                "url": "https://example.com/cps3_demo.zip"
              },
              "mvsc_homebrew": "https://example.com/mvsc_homebrew.zip"
            }
        """.trimIndent()

        val parsedDict = RomCatalogManifestParser.parse(dictJson)
        assertEquals(2, parsedDict.size)
        assertEquals("cps3", parsedDict[0].targetFolder)
        assertEquals("cps2", parsedDict[1].targetFolder)
    }

    @Test
    fun `downloadAndRouteRom downloads verifies sha256 and routes to exact system subfolder`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val payload = "OPEN_SOURCE_NEOGEO_HOMEBREW_ZIP".toByteArray()
        val expectedSha256 = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("application/zip".toMediaType()))
                    .build()
            }
            .build()

        val allowlist = object : AllowedRomDataSource {
            override fun observeAllowedRoms(): Flow<List<AllowedRomEntry>> = MutableStateFlow(emptyList())
            override suspend fun findAllowedRomBySha256(sha256: String): Result<AllowedRomEntry?> =
                Result.success(
                    if (sha256 == expectedSha256) {
                        AllowedRomEntry(
                            id = expectedSha256,
                            title = "Homebrew Neo",
                            fileName = "homebrew_neo.zip",
                            system = ArcadeSystem.NEOGEO.code,
                            sha256 = expectedSha256,
                            expectedSizeBytes = payload.size.toLong(),
                            enabled = true
                        )
                    } else null
                )
        }

        val service = RomDownloadService(
            verificationService = RomVerificationService(allowlist),
            okHttpClient = fakeClient
        )

        val item = RomCatalogManifestParser.parse(
            """
            [
              {
                "id": "hb1",
                "title": "Homebrew Neo",
                "system": "neogeo",
                "fileName": "homebrew_neo.zip",
                "downloadUrl": "https://example.com/homebrew_neo.zip",
                "sha256": "$expectedSha256"
              }
            ]
            """.trimIndent()
        ).single()

        val outcome = service.downloadAndRouteRom(context, item).getOrThrow()
        assertTrue(outcome.verificationResult is RomVerificationResult.Verified)
        assertEquals("neogeo", outcome.routedFile.systemFolder)
        assertTrue(outcome.routedFile.displayPath.endsWith("neogeo/homebrew_neo.zip"))

        val baseDir = context.getExternalFilesDir("ROMs") ?: File(context.filesDir, "ROMs")
        val savedFile = File(File(baseDir, "neogeo"), "homebrew_neo.zip")
        assertTrue(savedFile.exists())
        assertEquals(payload.size.toLong(), savedFile.length())
    }

    @Test
    fun `parser supports nested system categories and portuguese keys`() {
        val nestedJson = """
            {
              "neogeo": [
                {
                  "nome": "Jogo NeoGeo Teste",
                  "download_url": "https://example.com/jogo_neo.zip"
                }
              ],
              "cps2": {
                "jogo_cps2": {
                  "nome": "Jogo CPS2",
                  "link": "https://example.com/jogo_cps2.zip"
                }
              }
            }
        """.trimIndent()

        val items = RomCatalogManifestParser.parse(nestedJson)
        assertEquals(2, items.size)
        assertEquals("neogeo", items[0].targetFolder)
        assertEquals("Jogo NeoGeo Teste", items[0].title)
        assertEquals("cps2", items[1].targetFolder)
        assertEquals("Jogo CPS2", items[1].title)
    }

    @Test
    fun `clicking quick download rom link fills json input and triggers catalog reload`() {
        var loadedUrl: String? = null

        composeTestRule.setContent {
            ArcadePulseTheme {
                RomJsonCatalogCard(
                    folderConfig = RomFolderConfig(),
                    catalogState = UiState.Success(emptyList()),
                    downloadState = RomDownloadUiState.Idle,
                    onPickFolder = {},
                    onClearFolder = {},
                    onLoadManifestUrl = { loadedUrl = it },
                    onImportManifestFile = {},
                    onDownloadRom = {},
                    onDismissDownloadStatus = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_rom_json_button").performClick()

        assertEquals(QUICK_ROM_JSON_URL, loadedUrl)
        composeTestRule.onNodeWithTag("json_catalog_url_input")
            .assertTextContains(QUICK_ROM_JSON_URL)
    }

    @Test
    fun `scanFolderRoms reads app-scoped ROMs subfolders and maps systems and titles`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseDir = context.getExternalFilesDir("ROMs") ?: File(context.filesDir, "ROMs")
        baseDir.deleteRecursively()

        val kofDir = File(baseDir, "neogeo").apply { mkdirs() }
        val kofFile = File(kofDir, "kof98.zip").apply { writeBytes("KOF98_DATA".toByteArray()) }
        val mvscDir = File(baseDir, "cps2").apply { mkdirs() }
        val mvscFile = File(mvscDir, "mvsc.zip").apply { writeBytes("MVSC_DATA".toByteArray()) }
        File(mvscDir, "readme.txt").writeText("ignored")

        assertTrue(RomStorageRouter.isSupportedRomFileName("kof98.zip"))
        assertTrue(RomStorageRouter.isSupportedRomFileName("sfiii3.chd"))
        assertFalse(RomStorageRouter.isSupportedRomFileName("readme.txt"))

        val scanned = RomStorageRouter.scanFolderRoms(context).getOrThrow()
        assertEquals(2, scanned.size)

        val kof = scanned.first { it.fileName == "kof98.zip" }
        assertEquals("The King of Fighters '98", kof.title)
        assertEquals(ArcadeSystem.NEOGEO, kof.system)
        assertEquals("neogeo", kof.subfolder)
        assertEquals(kofFile.length(), kof.sizeBytes)
        assertTrue(kof.documentUriString.startsWith("file://"))

        val mvsc = scanned.first { it.fileName == "mvsc.zip" }
        assertEquals("Marvel vs. Capcom", mvsc.title)
        assertEquals(ArcadeSystem.CPS2, mvsc.system)
        assertEquals("cps2", mvsc.subfolder)
        assertEquals(mvscFile.length(), mvsc.sizeBytes)
    }

    @Test
    fun `emulatorLauncher resolves FileProvider uri for file scheme and preserves saf content uri`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseDir = context.getExternalFilesDir("ROMs") ?: File(context.filesDir, "ROMs")
        val neoDir = File(baseDir, "neogeo").apply { mkdirs() }
        val romFile = File(neoDir, "garou.zip").apply { writeBytes("GAROU".toByteArray()) }

        val shareableLocalUri = EmulatorLauncher.resolveShareableUri(context, Uri.fromFile(romFile).toString())
        assertEquals("content", shareableLocalUri.scheme)
        assertEquals("${context.packageName}.fileprovider", shareableLocalUri.authority)

        val safUriString = "content://com.android.externalstorage.documents/tree/primary%3AGGPO%2FROMS/document/primary%3AGGPO%2FROMS%2Fkof98.zip"
        val resolvedSaf = EmulatorLauncher.resolveShareableUri(context, safUriString)
        assertEquals(safUriString, resolvedSaf.toString())

        val viewIntent = EmulatorLauncher.buildRomViewIntent(
            shareableUri = shareableLocalUri,
            fileName = "garou.zip",
            targetPackage = "com.ggpo.ggpoz"
        )
        assertEquals(Intent.ACTION_VIEW, viewIntent.action)
        assertEquals("application/zip", viewIntent.type)
        assertEquals("com.ggpo.ggpoz", viewIntent.`package`)
        assertTrue((viewIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    @Test
    fun `localFolderRomsCard triggers play and verify callbacks for scanned rom`() {
        var playedRom: LocalFolderRom? = null
        var verifiedRom: LocalFolderRom? = null
        val sampleRom = LocalFolderRom(
            id = "rom_kof98",
            title = "The King of Fighters '98",
            fileName = "kof98.zip",
            subfolder = "neogeo",
            system = ArcadeSystem.NEOGEO,
            sizeBytes = 2048L * 1024L,
            documentUriString = "content://example/kof98.zip"
        )

        composeTestRule.setContent {
            ArcadePulseTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    LocalFolderRomsCard(
                        folderConfig = RomFolderConfig(displayLabel = "GGPO/ROMS"),
                        folderRomsState = UiState.Success(listOf(sampleRom)),
                        installedEmulators = listOf(
                            InstalledEmulatorApp("com.ggpo.ggpoz", "GGPOZ", supportsDirectRomView = true)
                        ),
                        selectedEmulatorPackage = "com.ggpo.ggpoz",
                        onPickFolder = {},
                        onRefresh = {},
                        onSelectEmulatorPackage = {},
                        onPlayRom = { playedRom = it },
                        onVerifyRom = { verifiedRom = it }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("play_folder_rom_kof98.zip")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(sampleRom, playedRom)

        composeTestRule.onNodeWithTag("verify_folder_rom_kof98.zip")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(sampleRom, verifiedRom)
    }

    @Test
    fun `launchRom returns needsFallbackDialog instead of throwing when no emulator is installed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outcome = EmulatorLauncher.launchRom(
            context = context,
            documentUriString = "content://example/kof2002.zip",
            fileName = "kof2002.zip",
            preferredPackage = null
        ).getOrThrow()

        assertFalse(outcome.openedDirectlyWithFile)
        assertTrue(outcome.needsFallbackDialog)
    }

    @Test
    fun `emulatorNotFoundDialog triggers Arena, system chooser, and Play Store actions`() {
        var openedArena = false
        var dismissed = false
        var forcedFile: String? = null
        var storePkg: String? = null

        composeTestRule.setContent {
            ArcadePulseTheme {
                EmulatorNotFoundDialog(
                    fileName = "kof2002.zip",
                    documentUriString = "content://example/kof2002.zip",
                    onDismiss = { dismissed = true },
                    onOpenArena = { openedArena = true },
                    onForceSystemChooser = { _, name -> forcedFile = name },
                    onInstallEmulatorFromStore = { pkg -> storePkg = pkg }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fallback_system_chooser_button").performClick()
        assertEquals("kof2002.zip", forcedFile)

        composeTestRule.onNodeWithTag("fallback_install_lemuroid_button").performClick()
        assertEquals(EmulatorLauncher.PACKAGE_LEMUROID, storePkg)

        composeTestRule.onNodeWithTag("fallback_open_arena_button").performClick()
        assertTrue(dismissed)
        assertTrue(openedArena)
    }
}
