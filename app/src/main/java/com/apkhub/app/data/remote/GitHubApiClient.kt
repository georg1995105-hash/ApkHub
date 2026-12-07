package com.apkhub.app.data.remote

import com.apkhub.app.domain.logic.ReleaseChannelClassifier
import com.apkhub.app.domain.model.RateLimitInfo
import com.apkhub.app.domain.model.WorkflowConclusion
import com.apkhub.app.domain.model.WorkflowJobInfo
import com.apkhub.app.domain.model.WorkflowRunInfo
import com.apkhub.app.domain.model.WorkflowStatus
import com.apkhub.app.domain.model.WorkflowStepInfo
import com.apkhub.app.domain.model.ReleaseAsset
import com.apkhub.app.domain.model.ReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface GitHubResult<out T> {
    data class Success<T>(
        val data: T,
        val etag: String? = null,
        val rateLimit: RateLimitInfo? = null
    ) : GitHubResult<T>

    data class NotModified(
        val etag: String?,
        val rateLimit: RateLimitInfo?
    ) : GitHubResult<Nothing>

    data class Error(
        val message: String,
        val kind: ApiErrorKind,
        val httpCode: Int? = null,
        val rateLimit: RateLimitInfo? = null
    ) : GitHubResult<Nothing>
}

enum class ApiErrorKind {
    OFFLINE,
    TIMEOUT,
    RATE_LIMITED,
    NOT_FOUND,
    UNAUTHORIZED,
    SERVER_ERROR,
    PARSE_ERROR,
    UNKNOWN
}

class GitHubApiClient(
    private val httpClient: OkHttpClient,
    private val baseUrl: String = "https://api.github.com",
    private val userAgent: String = "APK-HUB-Android/1.0"
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun fetchRepository(
        owner: String,
        repo: String,
        token: String? = null
    ): GitHubResult<GitHubRepoDto> = withContext(Dispatchers.IO) {
        val url = "${baseUrl.trimEnd('/')}/repos/$owner/$repo"
        executeGet(url = url, token = token, etag = null) { body ->
            json.decodeFromString<GitHubRepoDto>(body)
        }
    }

    suspend fun fetchReleases(
        owner: String,
        repo: String,
        token: String? = null,
        etag: String? = null,
        perPage: Int = 30
    ): GitHubResult<List<ReleaseInfo>> = withContext(Dispatchers.IO) {
        val url = "${baseUrl.trimEnd('/')}/repos/$owner/$repo/releases?per_page=$perPage"
        executeGet(url = url, token = token, etag = etag) { body ->
            val dtos = json.decodeFromString<List<GitHubReleaseDto>>(body)
            dtos
                .filter { !it.draft && it.tagName.isNotBlank() }
                .map { dto ->
                    val displayName = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName
                    ReleaseInfo(
                        id = dto.id,
                        tagName = dto.tagName,
                        name = displayName,
                        body = dto.body.orEmpty(),
                        htmlUrl = dto.htmlUrl,
                        publishedAt = dto.publishedAt ?: dto.createdAt.orEmpty(),
                        isPrerelease = dto.prerelease,
                        isDraft = dto.draft,
                        channel = ReleaseChannelClassifier.classify(
                            tagName = dto.tagName,
                            releaseName = displayName,
                            isPrerelease = dto.prerelease
                        ),
                        assets = dto.assets
                            .filter { it.name.isNotBlank() && it.browserDownloadUrl.isNotBlank() }
                            .map { asset ->
                                ReleaseAsset(
                                    id = asset.id,
                                    name = asset.name,
                                    downloadUrl = asset.browserDownloadUrl,
                                    sizeBytes = asset.size,
                                    contentType = asset.contentType.orEmpty(),
                                    updatedAt = asset.updatedAt.orEmpty()
                                )
                            }
                    )
                }
        }
    }

    suspend fun fetchTextAsset(
        downloadUrl: String,
        token: String? = null,
        maxBytes: Int = 64 * 1024
    ): String? = fetchTextAssetResult(downloadUrl, token, maxBytes).getOrNull()

    suspend fun fetchTextAssetResult(
        downloadUrl: String,
        token: String? = null,
        maxBytes: Int = 64 * 1024
    ): Result<String> = withContext(Dispatchers.IO) {
        val url = GitHubAssetAccess.secureUrl(downloadUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Укажите корректную HTTPS-ссылку на файл.")
            )
        if (maxBytes <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректный лимит размера файла."))
        }

        try {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
            GitHubAssetAccess.tokenFor(url, token)?.let {
                builder.header("Authorization", "Bearer $it")
            }
            // OkHttp removes Authorization on cross-origin redirects; do not
            // follow a redirect that changes the transport from HTTPS to HTTP.
            val client = httpClient.newBuilder().followSslRedirects(false).build()
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Не удалось загрузить файл (HTTP ${response.code}).")
                    )
                }
                val body = response.body ?: return@withContext Result.failure(
                    IOException("Сервер вернул пустой ответ.")
                )
                val source = body.source()
                if (body.contentLength() > maxBytes || source.request(maxBytes.toLong() + 1)) {
                    return@withContext Result.failure(
                        IOException("Размер файла превышает допустимый предел.")
                    )
                }
                Result.success(source.readUtf8())
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            Result.failure(IOException("Превышено время ожидания ответа сервера."))
        } catch (_: IOException) {
            Result.failure(IOException("Ошибка сети при загрузке файла. Проверьте соединение."))
        } catch (_: IllegalArgumentException) {
            Result.failure(IllegalArgumentException("Некорректные параметры загрузки файла."))
        }
    }

    suspend fun fetchWorkflowRuns(
        owner: String,
        repo: String,
        token: String? = null,
        perPage: Int = 15
    ): GitHubResult<List<WorkflowRunInfo>> = withContext(Dispatchers.IO) {
        val url = "${baseUrl.trimEnd('/')}/repos/$owner/$repo/actions/runs?per_page=$perPage"
        executeGet(url = url, token = token, etag = null) { body ->
            val dto = json.decodeFromString<GitHubWorkflowRunsDto>(body)
            dto.workflowRuns.map { run ->
                WorkflowRunInfo(
                    id = run.id,
                    name = run.displayTitle?.takeIf { it.isNotBlank() } ?: run.name.orEmpty(),
                    workflowName = run.name.orEmpty(),
                    headBranch = run.headBranch.orEmpty(),
                    event = run.event.orEmpty(),
                    status = WorkflowStatus.from(run.status),
                    conclusion = WorkflowConclusion.from(run.conclusion),
                    runNumber = run.runNumber,
                    htmlUrl = run.htmlUrl,
                    createdAt = run.createdAt.orEmpty(),
                    updatedAt = run.updatedAt.orEmpty(),
                    headSha = run.headSha,
                    commitMessage = run.headCommit?.message?.lineSequence()?.firstOrNull()
                )
            }
        }
    }

    suspend fun fetchJobsForRun(
        owner: String,
        repo: String,
        runId: Long,
        token: String? = null
    ): GitHubResult<List<WorkflowJobInfo>> = withContext(Dispatchers.IO) {
        val url = "${baseUrl.trimEnd('/')}/repos/$owner/$repo/actions/runs/$runId/jobs"
        executeGet(url = url, token = token, etag = null) { body ->
            val dto = json.decodeFromString<GitHubJobsDto>(body)
            dto.jobs.map { job ->
                WorkflowJobInfo(
                    id = job.id,
                    name = job.name,
                    status = WorkflowStatus.from(job.status),
                    conclusion = WorkflowConclusion.from(job.conclusion),
                    startedAt = job.startedAt,
                    completedAt = job.completedAt,
                    htmlUrl = job.htmlUrl,
                    steps = job.steps
                        .sortedBy { it.number }
                        .map { step ->
                            WorkflowStepInfo(
                                name = step.name,
                                status = WorkflowStatus.from(step.status),
                                conclusion = WorkflowConclusion.from(step.conclusion),
                                number = step.number
                            )
                        }
                )
            }
        }
    }

    suspend fun fetchOwnerRepos(
        owner: String,
        token: String? = null,
        perPage: Int = 100
    ): GitHubResult<List<GitHubUserRepoDto>> = withContext(Dispatchers.IO) {
        val url = "${baseUrl.trimEnd('/')}/users/$owner/repos?per_page=$perPage&sort=pushed&type=owner"
        executeGet(url = url, token = token, etag = null) { body ->
            json.decodeFromString<List<GitHubUserRepoDto>>(body)
        }
    }

    private fun <T> executeGet(
        url: String,
        token: String?,
        etag: String?,
        parser: (String) -> T
    ): GitHubResult<T> {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", userAgent)

        if (!token.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer ${token.trim()}")
        }
        if (!etag.isNullOrBlank()) {
            reqBuilder.header("If-None-Match", etag)
        }

        return try {
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val rateLimit = parseRateLimit(response)
                when (response.code) {
                    200 -> {
                        val rawBody = response.body?.string().orEmpty()
                        try {
                            val parsed = parser(rawBody)
                            GitHubResult.Success(
                                data = parsed,
                                etag = response.header("ETag"),
                                rateLimit = rateLimit
                            )
                        } catch (e: SerializationException) {
                            GitHubResult.Error(
                                message = "Некорректный формат ответа GitHub API: ${e.message ?: "ошибка JSON"}",
                                kind = ApiErrorKind.PARSE_ERROR,
                                httpCode = 200,
                                rateLimit = rateLimit
                            )
                        }
                    }
                    304 -> GitHubResult.NotModified(
                        etag = response.header("ETag") ?: etag,
                        rateLimit = rateLimit
                    )
                    401 -> GitHubResult.Error(
                        message = "Неверный или просроченный GitHub Token (HTTP 401).",
                        kind = ApiErrorKind.UNAUTHORIZED,
                        httpCode = 401,
                        rateLimit = rateLimit
                    )
                    403, 429 -> {
                        val isLimit = response.code == 429 ||
                            (rateLimit != null && rateLimit.remaining <= 0) ||
                            response.header("Retry-After") != null
                        if (isLimit) {
                            GitHubResult.Error(
                                message = "Превышен лимит запросов GitHub API. Используются кешированные данные; добавьте GitHub Token в Настройках для лимита 5000/час.",
                                kind = ApiErrorKind.RATE_LIMITED,
                                httpCode = response.code,
                                rateLimit = rateLimit?.copy(isRateLimited = true)
                                    ?: RateLimitInfo(remaining = 0, isRateLimited = true)
                            )
                        } else {
                            GitHubResult.Error(
                                message = "Доступ к репозиторию запрещён (HTTP ${response.code}).",
                                kind = ApiErrorKind.UNAUTHORIZED,
                                httpCode = response.code,
                                rateLimit = rateLimit
                            )
                        }
                    }
                    404 -> GitHubResult.Error(
                        message = "Репозиторий или релизы не найдены (HTTP 404). Проверьте ссылку и публичность репозитория.",
                        kind = ApiErrorKind.NOT_FOUND,
                        httpCode = 404,
                        rateLimit = rateLimit
                    )
                    in 500..599 -> GitHubResult.Error(
                        message = "Временная ошибка сервера GitHub (HTTP ${response.code}).",
                        kind = ApiErrorKind.SERVER_ERROR,
                        httpCode = response.code,
                        rateLimit = rateLimit
                    )
                    else -> GitHubResult.Error(
                        message = "Неожиданный ответ GitHub (HTTP ${response.code}).",
                        kind = ApiErrorKind.UNKNOWN,
                        httpCode = response.code,
                        rateLimit = rateLimit
                    )
                }
            }
        } catch (_: UnknownHostException) {
            GitHubResult.Error(
                message = "Нет подключения к интернету. Показаны сохранённые данные.",
                kind = ApiErrorKind.OFFLINE
            )
        } catch (_: SocketTimeoutException) {
            GitHubResult.Error(
                message = "Превышено время ожидания ответа от GitHub.",
                kind = ApiErrorKind.TIMEOUT
            )
        } catch (e: IOException) {
            GitHubResult.Error(
                message = "Сетевая ошибка: ${e.localizedMessage ?: "нет связи с сервером"}.",
                kind = ApiErrorKind.OFFLINE
            )
        }
    }

    private fun parseRateLimit(response: Response): RateLimitInfo? {
        val limit = response.header("X-RateLimit-Limit")?.toIntOrNull() ?: return null
        val remaining = response.header("X-RateLimit-Remaining")?.toIntOrNull() ?: return null
        val reset = response.header("X-RateLimit-Reset")?.toLongOrNull() ?: 0L
        return RateLimitInfo(
            limit = limit,
            remaining = remaining,
            resetEpochSeconds = reset,
            isRateLimited = remaining <= 0
        )
    }
}
