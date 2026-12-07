package com.apkhub.app.domain.model

/** Origin of a reported version, kept separate so nothing is treated as a blind source of truth. */
enum class VersionOrigin(val label: String) {
    DEVICE("На устройстве"),
    STABLE_TAG("Стабильная (тег)"),
    OTA("OTA"),
    RUSTORE("RuStore")
}

/** A single version reading from one origin, with its date and provenance. */
data class VersionReading(
    val origin: VersionOrigin,
    val versionName: String?,
    val versionCode: Long?,
    val date: String?,
    val sourceNote: String?,
    val present: Boolean
) {
    val displayVersion: String get() = versionName?.takeIf { it.isNotBlank() } ?: "—"
}

/**
 * The four independent version readings for one app plus derived diagnostics.
 * Built in [com.apkhub.app.domain.logic.VersionSourceResolver].
 */
data class VersionSourceSnapshot(
    val device: VersionReading,
    val stableTag: VersionReading,
    val ota: VersionReading,
    val ruStore: VersionReading,
    val diagnostics: List<VersionDiscrepancy>
) {
    val all: List<VersionReading> get() = listOf(device, stableTag, ota, ruStore)
    val hasProblem: Boolean get() = diagnostics.any { it.severity == DiscrepancySeverity.ERROR }
    val hasWarning: Boolean get() = diagnostics.any { it.severity == DiscrepancySeverity.WARNING }
}

data class VersionDiscrepancy(
    val severity: DiscrepancySeverity,
    val title: String,
    val detail: String
)

enum class DiscrepancySeverity { INFO, WARNING, ERROR }
