package com.apkhub.app.data

import androidx.sqlite.db.SupportSQLiteDatabase
import com.apkhub.app.data.local.ApkHubDatabase
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkHubMigrationTest {

    @Test
    fun migrationOneToTwoOnlyAddsColumnsWithoutReplacingAnyTable() {
        val sql = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            check(method.name == "execSQL")
            sql += args!![0] as String
            null
        } as SupportSQLiteDatabase

        ApkHubDatabase.MIGRATION_1_2.migrate(db)

        assertTrue(sql.all { it.startsWith("ALTER TABLE tracked_apps ADD COLUMN ") })
        val expected = setOf(
            "hidden", "otaManifestUrl", "otaVersionName", "otaVersionCode",
            "otaApkUrl", "otaSha256", "otaSizeBytes", "otaSource", "otaCheckedAt",
            "ruStoreVersionName", "ruStoreVersionCode", "ruStoreCheckedAt",
            "lastBuildRunId", "lastBuildConclusion"
        )
        val added = sql.map { it.substringAfter(" ADD COLUMN ").substringBefore(" ") }
        assertEquals(expected.size, sql.size)
        assertEquals(expected, added.toSet())
        val defaultZero = setOf("hidden", "otaSizeBytes", "otaCheckedAt", "ruStoreCheckedAt", "lastBuildRunId")
        assertEquals(defaultZero, sql.filter { it.endsWith("INTEGER NOT NULL DEFAULT 0") }
            .map { it.substringAfter(" ADD COLUMN ").substringBefore(" ") }.toSet())
    }
}
