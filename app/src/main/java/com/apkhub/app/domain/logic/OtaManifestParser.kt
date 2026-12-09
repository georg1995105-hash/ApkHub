package com.apkhub.app.domain.logic

import com.apkhub.app.domain.model.OtaAsset
import com.apkhub.app.domain.model.OtaManifest
import com.apkhub.app.domain.model.OtaSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Parses OTA manifests in both dialects used across the owner's repositories
 * without assuming a single schema. Returns null for input that is not a usable
 * manifest so callers can fall back to GitHub releases.
 */
object OtaManifestParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val sha256Regex = Regex("""(?i)\b([a-f0-9]{64})\b""")

    fun parse(raw: String?, manifestUrl: String? = null, expectedPackage: String? = null): OtaManifest? {
        if (raw.isNullOrBlank()) return null
        val root = try {
            json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return null
        }
        // The File Pro/Передача immutable APK branch publishes an identity array.
        if (root is JsonArray && manifestUrl != null && expectedPackage != null) {
            val uri = runCatching { java.net.URI(manifestUrl) }.getOrNull() ?: return null
            if (uri.scheme != "https" || uri.host != "raw.githubusercontent.com" ||
                !uri.path.endsWith("/RELEASE_IDENTITY.json")) return null
            val record = root.mapNotNull { it as? JsonObject }.filter {
                it.str("package") == expectedPackage &&
                    it.str("abi") == "universal" && it.str("signature_verified") == "true" &&
                    it.str("debuggable") == "false"
            }.maxByOrNull { it.long("version_code") ?: -1L } ?: return null
            val code = record.long("version_code")?.takeIf { it > 0 } ?: return null
            val file = record.str("file")?.takeIf {
                it.matches(Regex("[A-Za-z0-9._-]+-vc" + code + "-universal\\.apk"))
            } ?: return null
            val hash = normalizeSha(record.str("sha256")) ?: return null
            return OtaManifest(
                source = OtaSource.BRANCH_FILE, versionName = record.str("version_name"),
                versionCode = code, tagName = null, apkUrl = uri.resolve(file).toString(),
                apkName = file, sha256 = hash, sizeBytes = record.long("size", "sizeBytes"),
                notes = null
            )
        }
        val obj = root as? JsonObject ?: return null

        val assets = extractAssets(obj["assets"])
        val tagName = obj.str("tag_name", "tagName", "tag")
        val flatApkUrl = obj.str("apkUrl", "apk_url", "url", "downloadUrl", "download_url")
        val flatSize = obj.long("size", "sizeBytes", "apkSize")
        val topSha = normalizeSha(obj.str("sha256", "sha-256", "sha256sum", "digest", "checksum"))

        val apkAsset = pickApkAsset(assets)
        val apkUrl = flatApkUrl ?: apkAsset?.downloadUrl
        if (apkUrl.isNullOrBlank() && assets.isEmpty()) {
            // Nothing installable and no asset list: not a manifest we can use.
            if (obj.str("versionName", "versionCode", "version") == null) return null
        }

        val source = when {
            assets.isNotEmpty() -> OtaSource.RELEASE_ASSET
            flatApkUrl != null -> OtaSource.BRANCH_FILE
            else -> OtaSource.UNKNOWN
        }

        return OtaManifest(
            source = source,
            versionName = obj.str("versionName", "version_name", "version", "name")
                ?.takeUnless { looksLikeReleaseTitle(it, tagName) },
            versionCode = obj.long("versionCode", "version_code", "build", "buildNumber"),
            tagName = tagName,
            apkUrl = apkUrl,
            apkName = apkAsset?.name ?: apkUrl?.substringAfterLast('/')?.takeIf { it.isNotBlank() },
            sha256 = (apkAsset?.sha256 ?: topSha),
            sizeBytes = flatSize ?: apkAsset?.sizeBytes,
            notes = obj.str("notes", "body", "changelog", "releaseNotes", "release_notes"),
            assets = assets
        )
    }

    private fun extractAssets(element: kotlinx.serialization.json.JsonElement?): List<OtaAsset> {
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val url = o.str("browser_download_url", "downloadUrl", "download_url", "url", "apkUrl")
                ?: return@mapNotNull null
            val name = o.str("name", "fileName", "filename") ?: url.substringAfterLast('/')
            OtaAsset(
                name = name,
                downloadUrl = url,
                sizeBytes = o.long("size", "sizeBytes") ?: 0L,
                sha256 = normalizeSha(o.str("digest", "sha256", "sha-256", "checksum"))
            )
        }
    }

    private fun pickApkAsset(assets: List<OtaAsset>): OtaAsset? {
        val apks = assets.filter { it.name.lowercase().endsWith(".apk") }
        if (apks.isEmpty()) return null
        // Prefer a universal build, then the largest APK (usually the full package).
        return apks.firstOrNull { it.name.lowercase().contains("universal") }
            ?: apks.maxByOrNull { it.sizeBytes }
    }

    private fun normalizeSha(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val match = sha256Regex.find(value) ?: return null
        return match.groupValues[1].lowercase()
    }

    private fun looksLikeReleaseTitle(value: String, tagName: String?): Boolean {
        // Some release-asset manifests reuse "name" as a human title ("PHANTOM VPN 0.3.58").
        return value.contains(' ') && (tagName != null)
    }

    private fun JsonObject.str(vararg keys: String): String? {
        for (key in keys) {
            val prim = this[key] as? JsonPrimitive ?: continue
            val content = prim.contentOrNull ?: continue
            if (content.isNotBlank()) return content.trim()
        }
        return null
    }

    private fun JsonObject.long(vararg keys: String): Long? {
        for (key in keys) {
            val prim = this[key] as? JsonPrimitive ?: continue
            prim.longOrNull?.let { return it }
            prim.contentOrNull?.trim()?.toLongOrNull()?.let { return it }
        }
        return null
    }
}
