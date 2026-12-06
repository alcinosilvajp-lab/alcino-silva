package com.example.data.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.model.InstalledEmulatorApp
import java.io.File

data class EmulatorLaunchOutcome(
    val openedDirectlyWithFile: Boolean,
    val message: String,
    val needsFallbackDialog: Boolean = false
)

object EmulatorLauncher {

    const val PACKAGE_LEMUROID = "com.swordfish.lemuroid"
    const val PACKAGE_RETROARCH_64 = "com.retroarch.aarch64"

    private val KNOWN_EMULATOR_PACKAGES = listOf(
        "com.ggpo.ggpoz" to "GGPOZ",
        "com.ggpoz" to "GGPOZ",
        "com.ggpo" to "GGPO",
        "com.ggpo.android" to "GGPO Android",
        "org.ggpo.ggpoz" to "GGPOZ",
        "com.ggpo.client" to "GGPO",
        "com.retroarch.aarch64" to "RetroArch (64-bit)",
        "com.retroarch" to "RetroArch",
        "com.retroarch.ra32" to "RetroArch (32-bit)",
        "com.swordfish.lemuroid" to "Lemuroid",
        "com.seleuco.mame4droid2024" to "MAME4droid (2024)",
        "com.seleuco.mame4droid" to "MAME4droid",
        "com.seleuco.mame4all" to "MAME4all",
        "com.explusalpha.NeoEmu" to "NEO.emu",
        "com.b16h22.fbalpha" to "FBA / FinalBurn",
        "com.fba4droid" to "FBA4Droid"
    )

    fun detectInstalledEmulators(context: Context): List<InstalledEmulatorApp> {
        val pm = context.packageManager
        val discovered = linkedMapOf<String, InstalledEmulatorApp>()
        val directViewPackages = mutableSetOf<String>()

        listOf("application/zip", "application/x-zip-compressed", "application/octet-stream").forEach { mime ->
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse("content://com.example.dummy/rom.zip"), mime)
            }
            queryIntentHandlers(pm, viewIntent)
                .filter { it.activityInfo?.packageName != context.packageName }
                .forEach { resolveInfo ->
                    val pkg = resolveInfo.activityInfo?.packageName ?: return@forEach
                    directViewPackages += pkg
                    val isKnown = KNOWN_EMULATOR_PACKAGES.any { it.first == pkg }
                    if (isKnown || pkg.contains("retro", true) || pkg.contains("emu", true) ||
                        pkg.contains("mame", true) || pkg.contains("ggpo", true) ||
                        pkg.contains("fba", true) || pkg.contains("lemuroid", true)
                    ) {
                        val label = resolveInfo.loadLabel(pm).toString().ifBlank { pkg }
                        discovered[pkg] = InstalledEmulatorApp(
                            packageName = pkg,
                            label = label,
                            supportsDirectRomView = true
                        )
                    }
                }
        }

        KNOWN_EMULATOR_PACKAGES.forEach { (pkg, fallbackLabel) ->
            if (!discovered.containsKey(pkg) && pm.getLaunchIntentForPackage(pkg) != null) {
                val appLabel = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(fallbackLabel)
                discovered[pkg] = InstalledEmulatorApp(
                    packageName = pkg,
                    label = appLabel,
                    supportsDirectRomView = pkg in directViewPackages
                )
            }
        }

        return discovered.values.toList()
    }

    fun resolveShareableUri(context: Context, uriString: String): Uri {
        val parsed = Uri.parse(uriString)
        if (parsed.scheme.equals("file", ignoreCase = true)) {
            val path = parsed.path ?: error("Caminho do arquivo inválido.")
            return FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(path)
            )
        }
        return parsed
    }

    fun buildRomViewIntent(
        shareableUri: Uri,
        fileName: String,
        targetPackage: String? = null,
        mimeOverride: String? = null
    ): Intent {
        val mimeType = mimeOverride ?: if (fileName.endsWith(".zip", ignoreCase = true)) {
            "application/zip"
        } else {
            "application/octet-stream"
        }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareableUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
    }

    fun launchRom(
        context: Context,
        documentUriString: String,
        fileName: String,
        preferredPackage: String? = null
    ): Result<EmulatorLaunchOutcome> = runCatching {
        val shareableUri = resolveShareableUri(context, documentUriString)
        val pm = context.packageManager

        if (!preferredPackage.isNullOrBlank()) {
            val targetedView = buildRomViewIntent(shareableUri, fileName, preferredPackage)
            if (targetedView.resolveActivity(pm) != null) {
                context.startActivity(targetedView)
                return@runCatching EmulatorLaunchOutcome(
                    openedDirectlyWithFile = true,
                    message = "Abrindo $fileName no emulador selecionado!"
                )
            }
            val launchOnly = pm.getLaunchIntentForPackage(preferredPackage)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchOnly != null) {
                context.startActivity(launchOnly)
                return@runCatching EmulatorLaunchOutcome(
                    openedDirectlyWithFile = false,
                    message = "Emulador aberto! Como a pasta ROMS já está configurada, selecione \"$fileName\" lá dentro."
                )
            }
        }

        val genericView = buildRomViewIntent(shareableUri, fileName, targetPackage = null)
        val handlers = queryIntentHandlers(pm, genericView)
            .filter { it.activityInfo?.packageName != context.packageName }

        if (handlers.isNotEmpty()) {
            val chooser = Intent.createChooser(genericView, "Abrir $fileName com emulador").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            return@runCatching EmulatorLaunchOutcome(
                openedDirectlyWithFile = true,
                message = "Escolha o emulador para rodar $fileName."
            )
        }

        val installed = detectInstalledEmulators(context)
        val firstEmulator = installed.firstOrNull()
        if (firstEmulator != null) {
            val launchOnly = pm.getLaunchIntentForPackage(firstEmulator.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchOnly != null) {
                context.startActivity(launchOnly)
                return@runCatching EmulatorLaunchOutcome(
                    openedDirectlyWithFile = false,
                    message = "Abrindo ${firstEmulator.label}! Selecione \"$fileName\" na lista do emulador."
                )
            }
        }

        EmulatorLaunchOutcome(
            openedDirectlyWithFile = false,
            message = "Nenhum emulador externo detectado para $fileName.",
            needsFallbackDialog = true
        )
    }

    fun forceSystemChooser(
        context: Context,
        documentUriString: String,
        fileName: String
    ): Result<Unit> = runCatching {
        val shareableUri = resolveShareableUri(context, documentUriString)
        val intent = buildRomViewIntent(
            shareableUri = shareableUri,
            fileName = fileName,
            targetPackage = null,
            mimeOverride = "*/*"
        )
        val chooser = Intent.createChooser(intent, "Abrir $fileName com").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun openPlayStoreForEmulator(context: Context, packageName: String): Result<Unit> = runCatching {
        val webUri = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
        val intent = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    @Suppress("DEPRECATION")
    private fun queryIntentHandlers(pm: PackageManager, intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
}
