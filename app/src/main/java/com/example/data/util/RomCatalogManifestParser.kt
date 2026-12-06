package com.example.data.util

import com.example.data.model.ArcadeSystem
import com.example.data.model.RemoteRomCatalogItem
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

object RomCatalogManifestParser {

    private const val MAX_ENTRIES = 2000

    fun folderForSystem(system: ArcadeSystem): String = when (system) {
        ArcadeSystem.NEOGEO -> "neogeo"
        ArcadeSystem.CPS2 -> "cps2"
        ArcadeSystem.CPS3 -> "cps3"
        ArcadeSystem.ARCADE -> "arcade"
    }

    fun sanitizeFileName(raw: String, fallbackId: String): String {
        val base = raw.trim()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trimStart('.')
            .take(120)
        val clean = if (base.isBlank()) "${fallbackId.ifBlank { "arcade_rom" }}.zip" else base
        return if (clean.contains('.')) clean else "$clean.zip"
    }

    fun resolveSystem(rawSystem: String?, fileName: String): ArcadeSystem {
        val normalized = rawSystem.orEmpty().trim().lowercase()
        return when {
            normalized.contains("neogeo") || normalized.contains("neo-geo") ||
                normalized == "mvs" || normalized == "aes" -> ArcadeSystem.NEOGEO
            normalized.contains("cps3") || normalized.contains("cps-3") -> ArcadeSystem.CPS3
            normalized.contains("cps2") || normalized.contains("cps-2") -> ArcadeSystem.CPS2
            normalized.contains("fbneo") || normalized.contains("fba") ||
                normalized.contains("arcade") || normalized.contains("mame") -> {
                guessSystemFromFileName(fileName)
            }
            else -> guessSystemFromFileName(fileName)
        }
    }

    fun parse(jsonText: String): List<RemoteRomCatalogItem> {
        val trimmed = jsonText.trim()
        require(trimmed.isNotEmpty()) { "O arquivo JSON está vazio." }

        val parsed = JSONTokener(trimmed).nextValue()
        val items = mutableListOf<RemoteRomCatalogItem>()

        when (parsed) {
            is JSONArray -> {
                parseJsonArray(parsed, items, inheritedSystem = null)
            }
            is JSONObject -> {
                val containerArray = listOf(
                    "roms", "games", "items", "entries", "catalog", "data", "list", "jogos", "arquivos"
                ).firstNotNullOfOrNull { key -> parsed.optJSONArray(key) }
                if (containerArray != null) {
                    parseJsonArray(containerArray, items, inheritedSystem = null)
                } else {
                    parseDictionaryObject(parsed, items, inheritedSystem = null)
                }
            }
            else -> throw IllegalArgumentException("Formato JSON inválido: esperado objeto ou lista de ROMs.")
        }

        require(items.isNotEmpty()) {
            "Nenhuma ROM com URL HTTPS válida foi encontrada no manifesto JSON."
        }
        return items
    }

    private fun parseJsonArray(
        array: JSONArray,
        out: MutableList<RemoteRomCatalogItem>,
        inheritedSystem: ArcadeSystem?
    ) {
        val limit = minOf(array.length(), MAX_ENTRIES)
        for (i in 0 until limit) {
            if (out.size >= MAX_ENTRIES) break
            val obj = array.optJSONObject(i) ?: continue
            val url = extractUrl(obj) ?: continue
            val rawId = firstNonBlank(obj, "id", "rom", "shortName", "short_name", "slug")
                .ifBlank { "rom_$i" }
            val rawFileName = firstNonBlank(
                obj,
                "fileName", "filename", "file", "arquivo", "romName", "rom_name", "zip"
            ).ifBlank {
                url.substringAfterLast('/').substringBefore('?').ifBlank { "$rawId.zip" }
            }
            val fileName = sanitizeFileName(rawFileName, rawId)
            val title = firstNonBlank(obj, "title", "name", "nome", "game", "jogo", "label")
                .ifBlank { fileName.substringBeforeLast('.').replace('_', ' ') }
            val explicitSystem = firstNonBlank(
                obj,
                "system", "sistema", "emulator", "emulador", "platform", "plataforma", "console", "folder", "pasta"
            )
            val system = if (explicitSystem.isNotBlank()) {
                resolveSystem(explicitSystem, fileName)
            } else {
                inheritedSystem ?: resolveSystem(null, fileName)
            }
            val sha256 = obj.optString("sha256").trim().lowercase()
                .takeIf { it.matches(SHA256_REGEX) }
                .orEmpty()

            out += RemoteRomCatalogItem(
                id = "${rawId}_${out.size}",
                title = title.take(80),
                fileName = fileName,
                system = system,
                targetFolder = folderForSystem(system),
                downloadUrl = url,
                expectedSha256 = sha256
            )
        }
    }

    private fun parseDictionaryObject(
        obj: JSONObject,
        out: MutableList<RemoteRomCatalogItem>,
        inheritedSystem: ArcadeSystem?
    ) {
        val keys = obj.keys()
        var index = 0
        while (keys.hasNext() && out.size < MAX_ENTRIES) {
            val key = keys.next()
            val value = obj.opt(key)
            val keySystemHint = systemHintFromKey(key) ?: inheritedSystem
            when (value) {
                is String -> {
                    val url = validateHttpsUrl(value) ?: continue
                    val fileName = sanitizeFileName(
                        url.substringAfterLast('/').substringBefore('?').ifBlank { "$key.zip" },
                        key
                    )
                    val system = inheritedSystem ?: guessSystemFromFileName(fileName.ifBlank { key })
                    out += RemoteRomCatalogItem(
                        id = "${key}_${out.size}",
                        title = key.replace('_', ' ').replaceFirstChar { it.uppercase() }.take(80),
                        fileName = fileName,
                        system = system,
                        targetFolder = folderForSystem(system),
                        downloadUrl = url
                    )
                }
                is JSONArray -> {
                    parseJsonArray(value, out, inheritedSystem = keySystemHint)
                }
                is JSONObject -> {
                    val url = extractUrl(value)
                    if (url == null) {
                        parseDictionaryObject(value, out, inheritedSystem = keySystemHint)
                    } else {
                        val rawFileName = firstNonBlank(
                            value,
                            "fileName", "filename", "file", "arquivo", "romName", "rom_name", "zip"
                        ).ifBlank {
                            url.substringAfterLast('/').substringBefore('?').ifBlank { "$key.zip" }
                        }
                        val fileName = sanitizeFileName(rawFileName, key)
                        val title = firstNonBlank(value, "title", "name", "nome", "game", "jogo", "label")
                            .ifBlank { key.replace('_', ' ').replaceFirstChar { it.uppercase() } }
                        val explicitSystem = firstNonBlank(
                            value,
                            "system", "sistema", "emulator", "emulador", "platform", "plataforma", "console", "folder", "pasta"
                        )
                        val system = if (explicitSystem.isNotBlank()) {
                            resolveSystem(explicitSystem, fileName)
                        } else {
                            inheritedSystem ?: resolveSystem(null, fileName)
                        }
                        val sha256 = value.optString("sha256").trim().lowercase()
                            .takeIf { it.matches(SHA256_REGEX) }
                            .orEmpty()

                        out += RemoteRomCatalogItem(
                            id = "${key}_${out.size}",
                            title = title.take(80),
                            fileName = fileName,
                            system = system,
                            targetFolder = folderForSystem(system),
                            downloadUrl = url,
                            expectedSha256 = sha256
                        )
                    }
                }
            }
            index++
        }
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.optString(key).trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun systemHintFromKey(key: String): ArcadeSystem? {
        val normalized = key.trim().lowercase()
        return when {
            normalized.contains("neogeo") || normalized.contains("neo-geo") ||
                normalized == "mvs" || normalized == "aes" -> ArcadeSystem.NEOGEO
            normalized.contains("cps3") || normalized.contains("cps-3") -> ArcadeSystem.CPS3
            normalized.contains("cps2") || normalized.contains("cps-2") -> ArcadeSystem.CPS2
            normalized == "arcade" || normalized == "fba" || normalized == "fbneo" -> ArcadeSystem.ARCADE
            else -> null
        }
    }

    private fun extractUrl(obj: JSONObject): String? {
        val candidate = firstNonBlank(
            obj,
            "downloadUrl",
            "download_url",
            "romUrl",
            "rom_url",
            "fileUrl",
            "file_url",
            "url",
            "href",
            "link",
            "download",
            "src",
            "uri"
        )
        return validateHttpsUrl(candidate)
    }

    private fun validateHttpsUrl(raw: String): String? {
        val trimmed = raw.trim()
        return trimmed.takeIf {
            it.startsWith("https://", ignoreCase = true) && it.length > 10 && !it.contains(" ")
        }
    }

    private fun guessSystemFromFileName(fileName: String): ArcadeSystem {
        val lower = fileName.lowercase()
        return when {
            lower.contains("kof") || lower.contains("garou") ||
                lower.contains("mslug") || lower.contains("samsh") ||
                lower.contains("neogeo") || lower.contains("rbff") -> ArcadeSystem.NEOGEO
            lower.contains("sfiii") || lower.contains("jojo") ||
                lower.contains("redearth") || lower.contains("cps3") -> ArcadeSystem.CPS3
            lower.contains("ssf2") || lower.contains("mvsc") ||
                lower.contains("vsav") || lower.contains("sfa") ||
                lower.contains("cps2") -> ArcadeSystem.CPS2
            else -> ArcadeSystem.ARCADE
        }
    }

    private val SHA256_REGEX = Regex("^[a-f0-9]{64}$")
}
