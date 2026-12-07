package com.apkhub.app.domain

import com.apkhub.app.domain.logic.OtaManifestParser
import com.apkhub.app.domain.logic.VersionSourceResolver
import com.apkhub.app.domain.model.DiscrepancySeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionSourceResolverTest {

    @Test
    fun flagsUpdateWhenDeviceBehindStableTag() {
        val snap = VersionSourceResolver.resolve(
            VersionSourceResolver.Inputs(
                installedVersionName = "0.3.55", installedVersionCode = 3550, installedDate = "2026-12-01",
                stableTag = "v0.3.58", stableVersionName = "0.3.58", stableDate = "2026-12-04", stableSourceNote = "Тег релиза v0.3.58",
                ota = null
            )
        )
        assertTrue(snap.device.present)
        assertTrue(snap.diagnostics.any { it.title == "Доступно обновление" })
        assertFalse(snap.hasProblem)
    }

    @Test
    fun warnsWhenOtaLagsBehindStableTag() {
        val ota = OtaManifestParser.parse("""{"tag_name":"v0.3.56","assets":[{"name":"x.apk","browser_download_url":"https://x/x.apk","size":1}]}""")
        val snap = VersionSourceResolver.resolve(
            VersionSourceResolver.Inputs(
                installedVersionName = "0.3.55", installedVersionCode = 3550, installedDate = null,
                stableTag = "v0.3.58", stableVersionName = "0.3.58", stableDate = null, stableSourceNote = null,
                ota = ota
            )
        )
        assertTrue(snap.hasWarning)
        assertTrue(snap.diagnostics.any { it.title.contains("OTA отстаёт") })
    }

    @Test
    fun infoWhenRuStoreLagsBehindStable() {
        val snap = VersionSourceResolver.resolve(
            VersionSourceResolver.Inputs(
                installedVersionName = "0.3.58", installedVersionCode = 3580, installedDate = null,
                stableTag = "v0.3.58", stableVersionName = "0.3.58", stableDate = null, stableSourceNote = null,
                ota = null,
                ruStoreVersionName = "0.3.57"
            )
        )
        assertTrue(snap.ruStore.present)
        assertTrue(snap.diagnostics.any { it.title == "RuStore отстаёт" && it.severity == DiscrepancySeverity.INFO })
    }

    @Test
    fun warnsWhenInstalledBuildNewerThanAllChannels() {
        val snap = VersionSourceResolver.resolve(
            VersionSourceResolver.Inputs(
                installedVersionName = "0.4.0-test", installedVersionCode = 4000, installedDate = null,
                stableTag = "v0.3.58", stableVersionName = "0.3.58", stableDate = null, stableSourceNote = null,
                ota = OtaManifestParser.parse("""{"tag_name":"v0.3.58","assets":[{"name":"x.apk","browser_download_url":"https://x/x.apk","size":1}]}""")
            )
        )
        assertTrue(snap.diagnostics.any { it.title.contains("новее релизов") })
    }

    @Test
    fun missingSourcesProduceNoFalseDiagnostics() {
        val snap = VersionSourceResolver.resolve(
            VersionSourceResolver.Inputs(
                installedVersionName = null, installedVersionCode = null, installedDate = null,
                stableTag = null, stableVersionName = null, stableDate = null, stableSourceNote = null,
                ota = null
            )
        )
        assertEquals(0, snap.diagnostics.size)
        assertFalse(snap.device.present)
        assertFalse(snap.stableTag.present)
    }
}
