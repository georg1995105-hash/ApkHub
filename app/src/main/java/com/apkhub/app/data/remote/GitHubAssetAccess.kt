package com.apkhub.app.data.remote

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Public asset URLs are configurable by users and repository owners. Never
 * send a GitHub token to an unrelated server or over an insecure connection.
 */
internal object GitHubAssetAccess {
    private val credentialHosts = setOf(
        "github.com", "api.github.com", "raw.githubusercontent.com"
    )

    fun secureUrl(raw: String): HttpUrl? {
        return raw.trim().toHttpUrlOrNull()?.takeIf {
            it.isHttps && it.username.isEmpty() && it.password.isEmpty()
        }
    }

    fun tokenFor(url: HttpUrl, token: String?): String? {
        return token?.trim()?.takeIf {
            it.isNotBlank() &&
                url.isHttps && url.port == 443 &&
                url.username.isEmpty() && url.password.isEmpty() &&
                url.host in credentialHosts
        }
    }
}
