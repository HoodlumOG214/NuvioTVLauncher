package com.nuvio.tv.core.anantplay

import android.net.Uri
import java.net.HttpURLConnection
import java.net.URL

object AnantLinkFilter {
    private val PANEL = Regex(
        "(?i)/iptv/[a-z0-9]{10,}/\\d+/index\\.m3u8?|/play/\\d+/[a-z0-9]{8,}/|[?&](token|username|password)="
    )
    private val ACCOUNT = Regex("^/(?:live/|movie/|series/)?[^/]+/[^/]+/\\d+(?:\\.\\w+)?$")
    private val VOD = Regex("(?i)\\.(mp4|mkv|avi|mov|wmv|flv|mpg|mpeg|webm|m4v)(\\?|$)")
    private val CAM = Regex("(?i)mycamtv\\W*#?\\d+|\\bradio\\b|short film|\\d+ ?kbit")
    private val OLERO = Regex("(?i)\\bolero\\b")

    private const val DEFAULT_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Mobile Safari/537.36"

    fun isPanelOrAccount(url: String): Boolean {
        if (PANEL.containsMatchIn(url)) return true
        val path = Uri.parse(url).path.orEmpty()
        return ACCOUNT.matches(path)
    }

    fun isVod(url: String): Boolean = VOD.containsMatchIn(url)

    fun isNoiseChannel(name: String, allowAdultNoise: Boolean = false): Boolean {
        if (OLERO.containsMatchIn(name)) return true
        return !allowAdultNoise && CAM.containsMatchIn(name)
    }

    fun isReachable(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 8000): Boolean =
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "HEAD"
                setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_UA)
                headers.forEach { (k, v) -> if (!k.equals("User-Agent", true)) setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                code in 200..399
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
}
