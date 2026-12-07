package com.apkhub.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubRepoDto(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val description: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val owner: GitHubOwnerDto = GitHubOwnerDto(),
    val archived: Boolean = false
)

@Serializable
data class GitHubOwnerDto(
    val login: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null
)

@Serializable
data class GitHubReleaseDto(
    val id: Long = 0L,
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class GitHubWorkflowRunsDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("workflow_runs") val workflowRuns: List<GitHubWorkflowRunDto> = emptyList()
)

@Serializable
data class GitHubWorkflowRunDto(
    val id: Long = 0L,
    val name: String? = null,
    @SerialName("display_title") val displayTitle: String? = null,
    @SerialName("head_branch") val headBranch: String? = null,
    @SerialName("run_number") val runNumber: Long = 0L,
    val event: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("head_sha") val headSha: String = "",
    @SerialName("head_commit") val headCommit: GitHubHeadCommitDto? = null
)

@Serializable
data class GitHubHeadCommitDto(
    val message: String? = null
)

@Serializable
data class GitHubJobsDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val jobs: List<GitHubJobDto> = emptyList()
)

@Serializable
data class GitHubJobDto(
    val id: Long = 0L,
    val name: String = "",
    val status: String? = null,
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val steps: List<GitHubStepDto> = emptyList()
)

@Serializable
data class GitHubStepDto(
    val name: String = "",
    val status: String? = null,
    val conclusion: String? = null,
    val number: Int = 0
)

@Serializable
data class GitHubUserRepoDto(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val description: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val owner: GitHubOwnerDto = GitHubOwnerDto(),
    val fork: Boolean = false,
    val archived: Boolean = false,
    val language: String? = null,
    @SerialName("pushed_at") val pushedAt: String? = null
)
