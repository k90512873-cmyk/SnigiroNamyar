package com.snigironamyar.app

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val downloadUrl: String
)

object UpdateChecker {
    private const val GITHUB_USER = "Raymesis_GitHub"
    private const val REPO_NAME = "SnigiroNamyar"

    suspend fun checkForUpdate(): ReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val apiUri = Uri.Builder()
                .scheme("https")
                .authority("api.github.com")
                .appendPath("repos")
                .appendPath(GITHUB_USER)
                .appendPath(REPO_NAME)
                .appendPath("releases")
                .appendPath("latest")
                .build()
                .toString()

            val url = URL(apiUri)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                connectTimeout = 5000
                readTimeout = 5000
            }

            if (conn.responseCode != 200) return@withContext null

            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val latestTag = json.optString("tag_name", "").removePrefix("v")
            val current = BuildConfig.VERSION_NAME.removePrefix("v")

            if (latestTag.isNotEmpty() && latestTag != current) {
                var apkUrl = json.optString("html_url", "")
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val browserUrl = asset.optString("browser_download_url", "")
                        if (browserUrl.endsWith(".apk")) {
                            apkUrl = browserUrl
                            break
                        }
                    }
                }
                return@withContext ReleaseInfo(tagName = "v$latestTag", downloadUrl = apkUrl)
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}
