package com.example.data.util

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ArcadeCatalog
import com.example.data.model.ArcadeSystem
import com.example.data.model.LocalFolderRom
import com.example.data.model.RomFolderConfig
import com.example.data.model.RoutedRomFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.romStorageDataStore by preferencesDataStore(name = "rom_storage_prefs")

object RomStorageRouter {

    private val KEY_TREE_URI = stringPreferencesKey("rom_tree_uri")
    private val KEY_FOLDER_LABEL = stringPreferencesKey("rom_folder_label")
    private val KEY_LAST_MANIFEST_URL = stringPreferencesKey("last_manifest_url")

    fun observeFolderConfig(context: Context): Flow<RomFolderConfig> {
        val appContext = context.applicationContext
        return appContext.romStorageDataStore.data.map { prefs ->
            RomFolderConfig(
                treeUriString = prefs[KEY_TREE_URI],
                displayLabel = prefs[KEY_FOLDER_LABEL] ?: "Pasta do App (ROMs/<sistema>)",
                lastManifestUrl = prefs[KEY_LAST_MANIFEST_URL].orEmpty()
            )
        }
    }

    suspend fun savePickedTreeUri(context: Context, treeUri: Uri): Result<RomFolderConfig> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
                }

                val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri)
                )
                val folderName = queryDocumentDisplayName(appContext.contentResolver, rootDocUri)
                    ?: treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null }
                    ?: "Pasta Selecionada"

                appContext.romStorageDataStore.edit { prefs ->
                    prefs[KEY_TREE_URI] = treeUri.toString()
                    prefs[KEY_FOLDER_LABEL] = folderName
                }

                observeFolderConfig(appContext).first()
            }
        }

    suspend fun clearPickedTreeUri(context: Context) {
        val appContext = context.applicationContext
        appContext.romStorageDataStore.edit { prefs ->
            prefs.remove(KEY_TREE_URI)
            prefs.remove(KEY_FOLDER_LABEL)
        }
    }

    suspend fun saveLastManifestUrl(context: Context, url: String) {
        val appContext = context.applicationContext
        appContext.romStorageDataStore.edit { prefs ->
            if (url.isBlank()) {
                prefs.remove(KEY_LAST_MANIFEST_URL)
            } else {
                prefs[KEY_LAST_MANIFEST_URL] = url.trim().take(500)
            }
        }
    }

    suspend fun routeFileToSystemFolder(
        context: Context,
        sourceFile: File,
        fileName: String,
        systemFolder: String
    ): Result<RoutedRomFile> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val safeFileName = RomCatalogManifestParser.sanitizeFileName(fileName, "rom")
            val safeFolder = systemFolder.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifBlank { "arcade" }
            val config = observeFolderConfig(appContext).first()

            val treeUriStr = config.treeUriString
            if (!treeUriStr.isNullOrBlank()) {
                val treeUri = Uri.parse(treeUriStr)
                val routedSaf = writeToSafTree(
                    resolver = appContext.contentResolver,
                    treeUri = treeUri,
                    rootLabel = config.displayLabel,
                    systemFolder = safeFolder,
                    fileName = safeFileName,
                    sourceFile = sourceFile
                )
                return@runCatching routedSaf
            }

            writeToAppScopedFolder(
                context = appContext,
                systemFolder = safeFolder,
                fileName = safeFileName,
                sourceFile = sourceFile
            )
        }
    }

    private fun writeToSafTree(
        resolver: ContentResolver,
        treeUri: Uri,
        rootLabel: String,
        systemFolder: String,
        fileName: String,
        sourceFile: File
    ): RoutedRomFile {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)

        val subFolderUri = findChildDocument(resolver, treeUri, rootDocId, systemFolder)
            ?: DocumentsContract.createDocument(
                resolver,
                rootDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                systemFolder
            )
            ?: error("Não foi possível criar a subpasta '$systemFolder' na pasta selecionada.")

        val subFolderDocId = DocumentsContract.getDocumentId(subFolderUri)
        findChildDocument(resolver, treeUri, subFolderDocId, fileName)?.let { existingUri ->
            runCatching { DocumentsContract.deleteDocument(resolver, existingUri) }
        }

        val mimeType = if (fileName.endsWith(".zip", ignoreCase = true)) {
            "application/zip"
        } else {
            "application/octet-stream"
        }
        val targetDocUri = DocumentsContract.createDocument(
            resolver,
            subFolderUri,
            mimeType,
            fileName
        ) ?: error("Não foi possível criar '$fileName' em $systemFolder/.")

        resolver.openOutputStream(targetDocUri, "w")?.use { output ->
            sourceFile.inputStream().use { input ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        } ?: error("Não foi possível gravar o arquivo na pasta selecionada.")

        return RoutedRomFile(
            displayPath = "$rootLabel/$systemFolder/$fileName",
            uriString = targetDocUri.toString(),
            systemFolder = systemFolder,
            isExternalTree = true
        )
    }

    private fun writeToAppScopedFolder(
        context: Context,
        systemFolder: String,
        fileName: String,
        sourceFile: File
    ): RoutedRomFile {
        val baseDir = context.getExternalFilesDir("ROMs") ?: File(context.filesDir, "ROMs")
        val targetDir = File(baseDir, systemFolder).apply { mkdirs() }
        val targetFile = File(targetDir, fileName)
        sourceFile.inputStream().use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        }
        return RoutedRomFile(
            displayPath = "ArcadePulse/ROMs/$systemFolder/$fileName",
            uriString = Uri.fromFile(targetFile).toString(),
            systemFolder = systemFolder,
            isExternalTree = false
        )
    }

    suspend fun scanFolderRoms(context: Context): Result<List<LocalFolderRom>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val config = observeFolderConfig(appContext).first()
                val treeUriStr = config.treeUriString
                if (!treeUriStr.isNullOrBlank()) {
                    val treeUri = Uri.parse(treeUriStr)
                    scanSafTreeRoms(appContext.contentResolver, treeUri)
                } else {
                    scanAppScopedRoms(appContext)
                }
            }
        }

    private fun scanSafTreeRoms(
        resolver: ContentResolver,
        treeUri: Uri
    ): List<LocalFolderRom> {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val collected = mutableListOf<LocalFolderRom>()
        collectSafChildren(
            resolver = resolver,
            treeUri = treeUri,
            parentDocId = rootDocId,
            subfolderLabel = "",
            depth = 0,
            out = collected
        )
        return collected.sortedBy { it.title.lowercase() }
    }

    private fun collectSafChildren(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        subfolderLabel: String,
        depth: Int,
        out: MutableList<LocalFolderRom>
    ) {
        if (depth > 2 || out.size >= MAX_SCANNED_ROMS) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

            while (cursor.moveToNext() && out.size < MAX_SCANNED_ROMS) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: continue
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val nextSub = if (subfolderLabel.isBlank()) name else "$subfolderLabel/$name"
                    collectSafChildren(resolver, treeUri, docId, nextSub, depth + 1, out)
                } else if (isSupportedRomFileName(name)) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    out += buildLocalFolderRom(
                        id = docUri.toString(),
                        fileName = name,
                        subfolder = subfolderLabel,
                        sizeBytes = size,
                        documentUriString = docUri.toString()
                    )
                }
            }
        }
    }

    private fun scanAppScopedRoms(context: Context): List<LocalFolderRom> {
        val baseDir = context.getExternalFilesDir("ROMs") ?: File(context.filesDir, "ROMs")
        if (!baseDir.exists()) return emptyList()
        val collected = mutableListOf<LocalFolderRom>()
        baseDir.walkTopDown()
            .maxDepth(3)
            .filter { it.isFile && isSupportedRomFileName(it.name) }
            .take(MAX_SCANNED_ROMS)
            .forEach { file ->
                val relParent = file.parentFile?.relativeToOrNull(baseDir)?.path.orEmpty()
                    .replace('\\', '/')
                    .trim('/')
                    .takeIf { it != "." }
                    .orEmpty()
                collected += buildLocalFolderRom(
                    id = file.absolutePath,
                    fileName = file.name,
                    subfolder = relParent,
                    sizeBytes = file.length(),
                    documentUriString = Uri.fromFile(file).toString()
                )
            }
        return collected.sortedBy { it.title.lowercase() }
    }

    internal fun buildLocalFolderRom(
        id: String,
        fileName: String,
        subfolder: String,
        sizeBytes: Long,
        documentUriString: String
    ): LocalFolderRom {
        val matchedPreset = ArcadeCatalog.presets.firstOrNull {
            it.romShortName.equals(fileName, ignoreCase = true)
        }
        val system = matchedPreset?.system
            ?: if (subfolder.isNotBlank()) {
                RomCatalogManifestParser.resolveSystem(subfolder, fileName)
            } else {
                RomCatalogManifestParser.resolveSystem(null, fileName)
            }
        val title = when {
            matchedPreset != null -> matchedPreset.title
            fileName.equals("neogeo.zip", ignoreCase = true) -> "BIOS NeoGeo (neogeo.zip)"
            else -> fileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
        }
        return LocalFolderRom(
            id = id,
            title = title,
            fileName = fileName,
            subfolder = subfolder,
            system = system,
            sizeBytes = sizeBytes,
            documentUriString = documentUriString
        )
    }

    internal fun isSupportedRomFileName(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return ROM_EXTENSIONS.any { lower.endsWith(it) }
    }

    private const val MAX_SCANNED_ROMS = 500
    private val ROM_EXTENSIONS = listOf(".zip", ".7z", ".rom", ".fba", ".bin", ".cue", ".chd", ".iso")

    private fun findChildDocument(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocumentId: String,
        targetDisplayName: String
    ): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                if (docId != null && name.equals(targetDisplayName, ignoreCase = true)) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    private fun queryDocumentDisplayName(resolver: ContentResolver, docUri: Uri): String? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return runCatching {
            resolver.query(docUri, projection, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
            }
        }.getOrNull()
    }
}
