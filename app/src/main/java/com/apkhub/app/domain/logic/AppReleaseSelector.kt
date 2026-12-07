package com.apkhub.app.domain.logic

import com.apkhub.app.domain.model.ReleaseChannel
import com.apkhub.app.domain.model.ReleaseInfo
import com.apkhub.app.domain.model.UnsupportedPackageFormat

/** App releases only, never standalone model/data assets or other project tags. */
object AppReleaseSelector {
    fun isApplicationRelease(release: ReleaseInfo): Boolean =
        !release.isDraft && release.assets.any { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) ||
                UnsupportedPackageFormat.detect(asset.name) != null
        }

    fun forChannel(releases: List<ReleaseInfo>, channel: ReleaseChannel): List<ReleaseInfo> =
        releases.filter { isApplicationRelease(it) && channel.includes(it.channel) }
            .sortedWith(compareByDescending<ReleaseInfo> { VersionComparator.parse(it.tagName) }
                .thenByDescending { VersionComparator.versionCodeFromTag(it.tagName) ?: 0L }
                .thenByDescending { it.publishedAt })

    fun latest(releases: List<ReleaseInfo>, channel: ReleaseChannel): ReleaseInfo? =
        forChannel(releases, channel).firstOrNull()
}
