package com.leslie.zcodemobile

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 检查更新(无第三方依赖)。
 * 先读仓库 main 分支的 version.json(raw.githubusercontent.com,国内网络通常可达),
 * 失败再回退 GitHub Releases API(可访问 GitHub 的网络环境)。
 */
object UpdateChecker {

    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/liruiqing76/zcode-mobile/main/version.json"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/liruiqing76/zcode-mobile/releases/latest"

    data class ReleaseInfo(
        val tagName: String,
        val htmlUrl: String,
        val apkUrl: String?,
        val body: String
    )

    /** 依次尝试各通道,全部失败时抛出最后一次异常 */
    fun fetchLatest(): ReleaseInfo {
        var lastError: Exception? = null
        for (fetcher in listOf(::fetchFromRawJson, ::fetchFromGitHubApi)) {
            try {
                return fetcher()
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: Exception("未知错误")
    }

    private fun fetchFromRawJson(): ReleaseInfo {
        val obj = JSONObject(get(VERSION_JSON_URL))
        val version = obj.optString("version")
        if (version.isEmpty()) throw Exception("version.json 缺少 version")
        val tag = obj.optString("tag").ifEmpty { "v$version" }
        val apkUrl = obj.optString("apk_url")
        return ReleaseInfo(
            tagName = tag,
            htmlUrl = obj.optString("release_url"),
            apkUrl = apkUrl.ifEmpty { null },
            body = obj.optString("notes")
        )
    }

    private fun fetchFromGitHubApi(): ReleaseInfo {
        val obj = JSONObject(get(LATEST_RELEASE_API))
        var apkUrl: String? = null
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk")) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
        }
        return ReleaseInfo(
            tagName = obj.optString("tag_name"),
            htmlUrl = obj.optString("html_url"),
            apkUrl = apkUrl,
            body = obj.optString("body")
        )
    }

    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ZCodeMobile")
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw Exception("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** 版本号比较(忽略 v 前缀,点分数字逐段比较):>0 表示 remote 比 current 新 */
    fun compareVersion(remote: String, current: String): Int {
        val r = numericParts(remote)
        val c = numericParts(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv - cv
        }
        return 0
    }

    private fun numericParts(v: String): List<Int> =
        v.trim().trimStart('v', 'V').split(".").map { it.toIntOrNull() ?: 0 }
}
