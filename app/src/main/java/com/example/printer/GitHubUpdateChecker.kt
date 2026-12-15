package com.example.printer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val publishedAt: String,
    val isNewer: Boolean
)

object GitHubUpdateChecker {

    sealed class UpdateSource {
        data class GitHubRepo(val slug: String) : UpdateSource()
        data class DirectJsonUrl(val url: String) : UpdateSource()
    }

    fun resolveUpdateSource(input: String): UpdateSource? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val isGitHubRepoUrl = trimmed.contains("github.com/", ignoreCase = true) &&
            !trimmed.contains("raw.githubusercontent.com", ignoreCase = true) &&
            !trimmed.endsWith(".json", ignoreCase = true)

        if (!isGitHubRepoUrl && (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true))) {
            return UpdateSource.DirectJsonUrl(trimmed)
        }

        val slug = normalizeRepoSlug(trimmed) ?: return null
        return UpdateSource.GitHubRepo(slug)
    }

    fun normalizeRepoSlug(input: String): String? {
        val trimmed = input.trim()
            .removeSuffix("/")
            .removeSuffix(".git")
        if (trimmed.isEmpty()) return null

        val path = if (trimmed.contains("github.com/", ignoreCase = true)) {
            trimmed.substringAfter("github.com/", "").trim('/')
        } else {
            trimmed.trim('/')
        }

        val parts = path.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]
        val valid = Regex("^[A-Za-z0-9._-]+$")
        return if (valid.matches(owner) && valid.matches(repo)) "$owner/$repo" else null
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteTag)
        val localParts = parseVersionParts(currentVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) {
            return remoteTag.trim().removePrefix("v").removePrefix("V") !=
                currentVersion.trim().removePrefix("v").removePrefix("V")
        }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.')
            .mapNotNull { segment ->
                val digits = segment.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
    }

    private fun optNonNullString(obj: JSONObject, key: String): String {
        return if (obj.isNull(key)) "" else obj.optString(key, "")
    }

    fun parseReleaseJson(jsonString: String, currentVersion: String): GitHubReleaseInfo {
        val obj = JSONObject(jsonString)
        val tagName = optNonNullString(obj, "tag_name").ifBlank { optNonNullString(obj, "name") }
        val title = optNonNullString(obj, "name").ifBlank { tagName }
        val body = optNonNullString(obj, "body").trim()
        val htmlUrl = optNonNullString(obj, "html_url")
        val publishedAt = optNonNullString(obj, "published_at")

        var apkUrl: String? = null
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = optNonNullString(asset, "name")
                val downloadUrl = optNonNullString(asset, "browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkUrl = downloadUrl
                    break
                }
            }
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            title = title,
            releaseNotes = body,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            publishedAt = publishedAt,
            isNewer = isNewerVersion(tagName, currentVersion)
        )
    }

    fun parseCustomJson(
        jsonString: String,
        currentVersion: String,
        fallbackUrl: String
    ): GitHubReleaseInfo {
        val obj = JSONObject(jsonString)
        val tagName = optNonNullString(obj, "version")
            .ifBlank { optNonNullString(obj, "tag_name") }
            .ifBlank { optNonNullString(obj, "versionName") }
        val title = optNonNullString(obj, "title")
            .ifBlank { optNonNullString(obj, "name") }
            .ifBlank { tagName }
        val notes = optNonNullString(obj, "notes")
            .ifBlank { optNonNullString(obj, "releaseNotes") }
            .ifBlank { optNonNullString(obj, "body") }
            .trim()
        val apkUrl = optNonNullString(obj, "apkUrl")
            .ifBlank { optNonNullString(obj, "downloadUrl") }
            .ifBlank { optNonNullString(obj, "url") }
            .ifBlank { null }
        val pageUrl = optNonNullString(obj, "htmlUrl")
            .ifBlank { optNonNullString(obj, "pageUrl") }
            .ifBlank { apkUrl ?: fallbackUrl }

        return GitHubReleaseInfo(
            tagName = tagName.ifBlank { currentVersion },
            title = title,
            releaseNotes = notes,
            htmlUrl = pageUrl,
            apkDownloadUrl = apkUrl,
            publishedAt = optNonNullString(obj, "publishedAt"),
            isNewer = tagName.isNotBlank() && isNewerVersion(tagName, currentVersion)
        )
    }

    suspend fun checkLatestRelease(
        repoInput: String,
        currentVersion: String
    ): Result<GitHubReleaseInfo> = withContext(Dispatchers.IO) {
        val source = resolveUpdateSource(repoInput)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Nguồn cập nhật không hợp lệ. Nhập owner/repo GitHub hoặc link JSON.")
            )

        val requestUrl = when (source) {
            is UpdateSource.GitHubRepo -> "https://api.github.com/repos/${source.slug}/releases/latest"
            is UpdateSource.DirectJsonUrl -> source.url
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL(requestUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json, application/json")
                setRequestProperty("User-Agent", "InNhanUSB-Android")
                setRequestProperty("Cache-Control", "no-cache")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND && source is UpdateSource.GitHubRepo) {
                conn.disconnect()
                conn = null
                val fallbackUrl = URL("https://api.github.com/repos/${source.slug}/releases?per_page=1")
                val fallbackConn = (fallbackUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "InNhanUSB-Android")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                conn = fallbackConn
                val fallbackCode = fallbackConn.responseCode
                if (fallbackCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext Result.failure(
                        IllegalStateException("Không tìm thấy repo ${source.slug} (hoặc repo đang để Private).")
                    )
                }
                if (fallbackCode !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("GitHub API trả về mã lỗi HTTP $fallbackCode.")
                    )
                }
                val listBody = fallbackConn.inputStream.bufferedReader().use { it.readText() }
                val arr = org.json.JSONArray(listBody)
                if (arr.length() == 0) {
                    return@withContext Result.failure(
                        IllegalStateException("Repo ${source.slug} chưa tạo Release nào kèm file .apk trên GitHub.")
                    )
                }
                val firstRelease = arr.getJSONObject(0).toString()
                return@withContext Result.success(parseReleaseJson(firstRelease, currentVersion))
            }

            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext Result.failure(
                    IllegalStateException("Không tìm thấy tệp JSON cập nhật (HTTP 404).")
                )
            }
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Máy chủ trả về mã lỗi HTTP $code.")
                )
            }

            val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
            val info = when (source) {
                is UpdateSource.GitHubRepo -> parseReleaseJson(responseBody, currentVersion)
                is UpdateSource.DirectJsonUrl -> parseCustomJson(responseBody, currentVersion, source.url)
            }
            Result.success(info)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Không kiểm tra được cập nhật: ${e.message}"))
        } finally {
            conn?.disconnect()
        }
    }
}
