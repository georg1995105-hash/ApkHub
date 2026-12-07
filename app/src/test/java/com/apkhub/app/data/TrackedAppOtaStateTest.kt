package com.apkhub.app.data

import com.apkhub.app.data.local.TrackedAppDao
import com.apkhub.app.data.local.TrackedAppEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackedAppOtaStateTest {
    @Test
    fun regularReleaseUpdatePreservesLatestOtaAndBuildMetadata() = runTest {
        val stale = TrackedAppEntity(id = 7, owner = "owner", repo = "repo", displayName = "App")
        val current = stale.copy(
            hidden = true,
            otaManifestUrl = "https://example.test/ota.json",
            otaVersionName = "2.0",
            otaVersionCode = 20,
            otaApkUrl = "https://example.test/app.apk",
            otaSha256 = "a".repeat(64),
            otaSizeBytes = 100L,
            otaSource = "BRANCH_FILE",
            otaCheckedAt = 123L,
            lastBuildRunId = 40L,
            lastBuildConclusion = "SUCCESS"
        )
        val dao = MemoryTrackedAppDao(current)

        // GitHub request started before the user bound the manifest or a build completed.
        dao.update(stale.copy(latestTag = "v2.0", lastCheckedAt = 456))

        assertEquals(
            current.copy(latestTag = "v2.0", lastCheckedAt = 456),
            dao.row
        )
    }

    private class MemoryTrackedAppDao(var row: TrackedAppEntity) : TrackedAppDao {
        override fun observeAll(): Flow<List<TrackedAppEntity>> = flowOf(listOf(row))
        override fun observeById(id: Long): Flow<TrackedAppEntity?> =
            flowOf(row.takeIf { it.id == id })
        override suspend fun getAllOnce(): List<TrackedAppEntity> = listOf(row)
        override suspend fun getById(id: Long): TrackedAppEntity? = row.takeIf { it.id == id }
        override suspend fun findByRepo(owner: String, repo: String): TrackedAppEntity? =
            row.takeIf { it.owner == owner && it.repo == repo }
        override suspend fun findByPackageName(packageName: String): TrackedAppEntity? =
            row.takeIf { it.packageName == packageName }
        override suspend fun insert(entity: TrackedAppEntity): Long {
            row = entity
            return row.id
        }
        override suspend fun updateRow(entity: TrackedAppEntity) { row = entity }
        override suspend fun deleteById(id: Long) = Unit
        override suspend fun setHidden(id: Long, hidden: Boolean) = Unit
        override suspend fun updateOtaMetadata(
            id: Long, url: String, versionName: String?, versionCode: Long?,
            apkUrl: String?, sha256: String?, sizeBytes: Long, source: String, checkedAt: Long
        ): Int = error("Unexpected updateOtaMetadata call")
        override suspend fun updateBuildState(id: Long, runId: Long, conclusion: String): Int =
            error("Unexpected updateBuildState call")
    }
}
