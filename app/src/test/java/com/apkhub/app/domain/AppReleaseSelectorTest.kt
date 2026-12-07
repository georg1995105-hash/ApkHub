package com.apkhub.app.domain

import com.apkhub.app.domain.logic.AppReleaseSelector
import com.apkhub.app.domain.model.ReleaseAsset
import com.apkhub.app.domain.model.ReleaseChannel
import com.apkhub.app.domain.model.ReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppReleaseSelectorTest {
    private fun release(tag: String, channel: ReleaseChannel, vararg files: String, draft: Boolean = false) =
        ReleaseInfo(1, tag, tag, "", "", "2026-12-07", channel != ReleaseChannel.STABLE,
            draft, channel, files.mapIndexed { index, file ->
                ReleaseAsset(index.toLong(), file, "https://example.com/$file", 123L)
            })

    @Test fun excludesModelAndMetadataOnlyTags() {
        val stable = release("personal-v0.1.31", ReleaseChannel.STABLE, "gallery-stable.apk", "ota.json")
        val model = release("models-smart-3", ReleaseChannel.BETA, "clip_image.onnx", "smart_meta.json")
        val metadata = release("v9.0.0", ReleaseChannel.STABLE, "ota.json")
        val releases = listOf(model, metadata, stable)
        assertEquals(listOf(stable), AppReleaseSelector.forChannel(releases, ReleaseChannel.TEST))
        assertEquals(stable, AppReleaseSelector.latest(releases, ReleaseChannel.STABLE))
        assertNull(AppReleaseSelector.latest(listOf(model, metadata), ReleaseChannel.TEST))
    }

    @Test fun resolvesStableIndependentlyOfBetaOrTestSelection() {
        val stable = release("v1.0.0", ReleaseChannel.STABLE, "app.apk")
        val beta = release("v2.0.0-beta", ReleaseChannel.BETA, "app.apk")
        val test = release("v3.0.0-test", ReleaseChannel.TEST, "app.apk")
        val draft = release("v9.0.0", ReleaseChannel.STABLE, "app.apk", draft = true)
        val releases = listOf(beta, test, stable, draft)
        assertEquals(test, AppReleaseSelector.latest(releases, ReleaseChannel.TEST))
        assertEquals(beta, AppReleaseSelector.latest(releases, ReleaseChannel.BETA))
        assertEquals(stable, AppReleaseSelector.latest(releases, ReleaseChannel.STABLE))
    }

    @Test fun keepsUnsupportedAndroidFormatsForExistingCompatibilityDiagnostics() {
        val unsupported = release("v1.0.0", ReleaseChannel.STABLE, "app.xapk")
        assertEquals(unsupported, AppReleaseSelector.latest(listOf(unsupported), ReleaseChannel.STABLE))
    }

    @Test fun selectsHigherExplicitVersionCodeWhenVersionNamesMatch() {
        val old = release("v0.12.17-release-vc32-5623bd7", ReleaseChannel.STABLE, "app.apk")
        val newer = release("v0.12.17-release-vc33-abcdef0", ReleaseChannel.STABLE, "app.apk")
        assertEquals(newer, AppReleaseSelector.latest(listOf(newer, old), ReleaseChannel.STABLE))
    }
}
