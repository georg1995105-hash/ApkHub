package com.apkhub.app.data

import com.apkhub.app.data.repository.BackupAppItem
import com.apkhub.app.data.repository.BackupPayload
import com.apkhub.app.data.repository.BackupSettingsItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPayloadSerializationTest {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun roundTripsBackupPayloadCleanly() {
        val original = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1763760000000L,
            apps = listOf(
                BackupAppItem(
                    owner = "ownerA",
                    repo = "appA",
                    displayName = "App A",
                    packageName = "com.example.appa",
                    channel = "BETA",
                    otaManifestUrl = "https://example.com/ota.json",
                    hidden = true
                )
            ),
            settings = BackupSettingsItem(
                defaultChannel = "STABLE",
                checkIntervalHours = 24L,
                wifiOnlyUpdates = true,
                themeMode = "GRAPHITE",
                selfUpdateRepo = "apkhub-android/apk-hub",
                autoDeleteApkAfterInstall = true,
                notifyBuildComplete = false,
                notifyBuildError = true,
                notifyNewVersion = false,
                notifyBuildProgress = true,
                discoveryOwner = "ownerA"
            )
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertEquals(original.schemaVersion, decoded.schemaVersion)
        assertEquals(1, decoded.apps.size)
        assertEquals("ownerA", decoded.apps.first().owner)
        assertEquals("BETA", decoded.apps.first().channel)
        assertEquals("GRAPHITE", decoded.settings?.themeMode)
        assertEquals(24L, decoded.settings?.checkIntervalHours)
        assertEquals("https://example.com/ota.json", decoded.apps.first().otaManifestUrl)
        assertTrue(decoded.apps.first().hidden)
        assertEquals(false, decoded.settings?.notifyBuildComplete)
        assertEquals(true, decoded.settings?.notifyBuildError)
        assertEquals(false, decoded.settings?.notifyNewVersion)
        assertEquals(true, decoded.settings?.notifyBuildProgress)
        assertEquals("ownerA", decoded.settings?.discoveryOwner)
        assertFalse(encoded.contains("githubToken"))
    }

    @Test
    fun importsExistingSchemaOneBackupsWithSafeDefaults() {
        val decoded = json.decodeFromString<BackupPayload>("""
            {"schemaVersion":1,"apps":[{"owner":"ownerA","repo":"appA","displayName":"App A"}],
             "settings":{"defaultChannel":"STABLE"}}
        """.trimIndent())
        assertNull(decoded.apps.single().otaManifestUrl)
        assertFalse(decoded.apps.single().hidden)
        assertNull(decoded.settings?.notifyBuildComplete)
        assertNull(decoded.settings?.notifyBuildError)
        assertNull(decoded.settings?.notifyNewVersion)
        assertNull(decoded.settings?.notifyBuildProgress)
        assertNull(decoded.settings?.discoveryOwner)
    }
}
