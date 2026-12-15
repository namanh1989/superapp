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

    suspend fun checkLatestRelease(
        repoInput: String,
        currentVersion: String
    ): Result<GitHubReleaseInfo> = withContext(Dispatchers.IO) {
        val slug = normalizeRepoSlug(repoInput)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Repo không hợp lệ. Nhập dạng owner/repo hoặc link GitHub.")
            )

        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$slug/releases/latest")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "InNhanUSB-Android")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext Result.failure(
                    IllegalStateException("Chưa có bản phát hành (Release) nào trên GitHub cho $slug.")
                )
            }
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("GitHub API trả về mã lỗi HTTP $code.")
                )
            }

            val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
            val info = parseReleaseJson(responseBody, currentVersion)
            Result.success(info)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Không kiểm tra được cập nhật: ${e.message}"))
        } finally {
            conn?.disconnect()
        }
    }
}
