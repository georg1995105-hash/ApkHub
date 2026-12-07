package com.apkhub.app.domain.model

/**
 * Normalised view of an external OTA manifest, independent of the concrete JSON
 * dialect it was parsed from. Phantom Release Center reads two real formats:
 *  - "asset digest" manifests shipped as a GitHub release asset
 *    (e.g. phantom-ota-metadata.json: tag_name/body/assets[].{name,size,digest,...}).
 *  - "flat" manifests committed to a branch
 *    (e.g. ota.json: versionCode/versionName/apkUrl/sha256/size/notes).
 */
data class OtaManifest(
    val source: OtaSource,
    val versionName: String?,
    val versionCode: Long?,
    val tagName: String?,
    val apkUrl: String?,
    val apkName: String?,
    val sha256: String?,
    val sizeBytes: Long?,
    val notes: String?,
    val assets: List<OtaAsset> = emptyList()
) {
    val hasInstallableApk: Boolean get() = !apkUrl.isNullOrBlank()
}

data class OtaAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256: String?
)

enum class OtaSource(val label: String) {
    RELEASE_ASSET("OTA-метаданные релиза"),
    BRANCH_FILE("OTA-манифест ветки"),
    UNKNOWN("OTA-манифест")
}
