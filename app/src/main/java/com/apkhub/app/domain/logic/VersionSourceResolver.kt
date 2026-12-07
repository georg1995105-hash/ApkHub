package com.apkhub.app.domain.logic

import com.apkhub.app.domain.model.DiscrepancySeverity
import com.apkhub.app.domain.model.OtaManifest
import com.apkhub.app.domain.model.VersionDiscrepancy
import com.apkhub.app.domain.model.VersionOrigin
import com.apkhub.app.domain.model.VersionReading
import com.apkhub.app.domain.model.VersionSourceSnapshot

/**
 * Combines the four independent version origins (device, stable release tag,
 * OTA manifest, RuStore) into one snapshot and derives human-readable
 * discrepancies. The stable release tag — not "GitHub Latest" — is the
 * reference for "newest official", matching the owner's release-branch model.
 */
object VersionSourceResolver {

    data class Inputs(
        val installedVersionName: String?,
        val installedVersionCode: Long?,
        val installedDate: String?,
        val stableTag: String?,
        val stableVersionName: String?,
        val stableDate: String?,
        val stableSourceNote: String?,
        val ota: OtaManifest?,
        val otaDate: String? = null,
        val ruStoreVersionName: String? = null,
        val ruStoreVersionCode: Long? = null,
        val ruStoreDate: String? = null
    )

    fun resolve(inputs: Inputs): VersionSourceSnapshot {
        val device = VersionReading(
            origin = VersionOrigin.DEVICE,
            versionName = inputs.installedVersionName,
            versionCode = inputs.installedVersionCode,
            date = inputs.installedDate,
            sourceNote = if (inputs.installedVersionName != null) "Установлено на устройстве" else "Не установлено",
            present = inputs.installedVersionName != null
        )

        val stable = VersionReading(
            origin = VersionOrigin.STABLE_TAG,
            versionName = inputs.stableVersionName ?: inputs.stableTag,
            versionCode = null,
            date = inputs.stableDate,
            sourceNote = inputs.stableSourceNote ?: inputs.stableTag?.let { "Тег релиза $it" },
            present = !inputs.stableTag.isNullOrBlank()
        )

        val ota = VersionReading(
            origin = VersionOrigin.OTA,
            versionName = inputs.ota?.versionName ?: inputs.ota?.tagName,
            versionCode = inputs.ota?.versionCode,
            date = inputs.otaDate,
            sourceNote = inputs.ota?.source?.label,
            present = inputs.ota != null
        )

        val ruStore = VersionReading(
            origin = VersionOrigin.RUSTORE,
            versionName = inputs.ruStoreVersionName,
            versionCode = inputs.ruStoreVersionCode,
            date = inputs.ruStoreDate,
            sourceNote = if (inputs.ruStoreVersionName != null) "RuStore API (чтение)" else "Нет данных RuStore",
            present = inputs.ruStoreVersionName != null
        )

        return VersionSourceSnapshot(
            device = device,
            stableTag = stable,
            ota = ota,
            ruStore = ruStore,
            diagnostics = buildDiagnostics(device, stable, ota, ruStore)
        )
    }

    private fun buildDiagnostics(
        device: VersionReading,
        stable: VersionReading,
        ota: VersionReading,
        ruStore: VersionReading
    ): List<VersionDiscrepancy> {
        val out = mutableListOf<VersionDiscrepancy>()

        // Device behind the newest official (stable tag).
        if (device.present && stable.present &&
            VersionComparator.isNewer(stable.versionName.orEmpty(), device.versionName.orEmpty())
        ) {
            out += VersionDiscrepancy(
                severity = DiscrepancySeverity.INFO,
                title = "Доступно обновление",
                detail = "Стабильная ${stable.displayVersion} новее установленной ${device.displayVersion}."
            )
        }

        // OTA disagrees with the stable release tag.
        if (ota.present && stable.present) {
            val cmp = compareOrNull(ota.versionName, stable.versionName)
            when {
                cmp != null && cmp > 0 -> out += VersionDiscrepancy(
                    DiscrepancySeverity.WARNING,
                    "OTA опережает тег релиза",
                    "OTA-манифест предлагает ${ota.displayVersion}, но стабильный тег — ${stable.displayVersion}. Проверьте, какой источник актуален."
                )
                cmp != null && cmp < 0 -> out += VersionDiscrepancy(
                    DiscrepancySeverity.WARNING,
                    "OTA отстаёт от тега релиза",
                    "OTA-манифест указывает ${ota.displayVersion}, тег релиза уже ${stable.displayVersion}. Обновление по OTA может не прийти."
                )
            }
        }

        // RuStore lags behind the newest official.
        if (ruStore.present && stable.present) {
            val cmp = compareOrNull(stable.versionName, ruStore.versionName)
            if (cmp != null && cmp > 0) {
                out += VersionDiscrepancy(
                    DiscrepancySeverity.INFO,
                    "RuStore отстаёт",
                    "В RuStore ${ruStore.displayVersion}, а стабильный релиз уже ${stable.displayVersion}."
                )
            }
        }

        // Device newer than every known channel — likely a test/CI build installed.
        val channels = listOfNotNull(
            stable.versionName.takeIf { stable.present },
            ota.versionName.takeIf { ota.present }
        )
        if (device.present && channels.isNotEmpty() &&
            channels.all { VersionComparator.isNewer(device.versionName.orEmpty(), it) }
        ) {
            out += VersionDiscrepancy(
                DiscrepancySeverity.WARNING,
                "Установлена версия новее релизов",
                "На устройстве ${device.displayVersion} — новее любого опубликованного канала. Возможно, установлена тестовая сборка."
            )
        }

        return out
    }

    private fun compareOrNull(a: String?, b: String?): Int? {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return null
        return VersionComparator.compare(a, b)
    }
}
