package com.apkhub.app.data

import com.apkhub.app.data.local.TrackedAppEntity
import com.apkhub.app.data.repository.verifiedOtaUpdate
import org.junit.Assert.*
import org.junit.Test

class OtaUpdateSelectionTest {
    private val entity = TrackedAppEntity(
        owner = "owner", repo = "repo", displayName = "App",
        packageName = "io.personal.filemanager", installedVersionName = "1.0",
        installedVersionCode = 10L, otaManifestUrl = "https://example.test/ota.json",
        otaVersionName = "2.0", otaVersionCode = 20L,
        otaApkUrl = "https://example.test/app.apk", otaSha256 = "a".repeat(64),
        otaSizeBytes = 1024L
    )

    @Test fun verifiedBoundNewerOtaIsAnUpdateEvenWithApiError() {
        val asset = requireNotNull(verifiedOtaUpdate(entity.copy(lastError = "Лимит GitHub API")))
        assertEquals("app.apk", asset.name)
        assertEquals(1024L, asset.sizeBytes)
    }
    @Test fun neverOffersOlderMissingHashOrUnsafeUrl() {
        assertNull(verifiedOtaUpdate(entity.copy(otaVersionCode = 10L)))
        assertNull(verifiedOtaUpdate(entity.copy(otaSha256 = null)))
        assertNull(verifiedOtaUpdate(entity.copy(otaApkUrl = "http://example.test/app.apk")))
        assertNull(verifiedOtaUpdate(entity.copy(packageName = null)))
        assertNull(verifiedOtaUpdate(entity.copy(channel = "BETA")))
    }
}
