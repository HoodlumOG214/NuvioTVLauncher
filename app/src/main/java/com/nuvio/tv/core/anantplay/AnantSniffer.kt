package com.nuvio.tv.core.anantplay

import android.net.Uri
import com.nuvio.tv.domain.model.ProxyHeaders
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBehaviorHints
import java.net.HttpURLConnection
import java.net.URL

object AnantSniffer {
    private val PROMO_PATH = Regex("/(promo|promos|preroll|pre-roll|bumper|bumpers)/", RegexOption.IGNORE_CASE)
    private val PICTURE_EXT = Regex("(?i)\\.(png|jpe?g|gif|webp)$")
    private const val MIN_MOVIE_BYTES = 100_000_000L

    data class Hit(
        val url: String,
        val isDash: Boolean,
        val isMaster: Boolean,
        val headers: Map<String, String>
    ) {
        fun toNuvioStream(
            sourceName: String,
            title: String? = null,
            quality: String? = null,
            addonName: String = "AnantPlay"
        ): Stream {
            val resolvedHeaders = asPageHeaders(url, headers).ifEmpty { null }
            return Stream(
                name = if (!quality.isNullOrBlank()) "$sourceName - $quality" else sourceName,
                title = title ?: sourceName,
                url = url,
                addonName = addonName,
                pluginSourceName = sourceName,
                addonLogo = null,
                description = if (isDash) "DASH" else "HLS",
                behaviorHints = StreamBehaviorHints(
                    notWebReady = null,
                    bingeGroup = "anantplay:$sourceName",
                    countryWhitelist = null,
                    proxyHeaders = resolvedHeaders?.let { ProxyHeaders(request = it, response = null) },
                    audioDelayMs = null,
                    audioDelayLanguage = null,
                    clearKeys = null
                ),
                infoHash = null,
                fileIdx = null,
                ytId = null,
                externalUrl = null,
                quality = quality,
                qualityValue = 0,
                subtitles = emptyList(),
                declaredType = if (isDash) "dash" else "hls"
            )
        }
    }

    fun pathOf(url: String): String =
        Uri.parse(url).path?.lowercase().orEmpty()

    fun isManifest(url: String): Boolean {
        val p = pathOf(url)
        if (PROMO_PATH.containsMatchIn(p)) return false
        return p.endsWith(".m3u8") || p.endsWith(".mpd") || p.endsWith(".flv")
    }

    fun isSubtitle(url: String): Boolean {
        val p = pathOf(url)
        return p.endsWith(".vtt") || p.endsWith(".srt")
    }

    fun maybeMovie(url: String, headers: Map<String, String>?): Boolean {
        val p = pathOf(url)
        if (p.endsWith(".mp4")) return true
        if (headers == null || !PICTURE_EXT.containsMatchIn(p)) return false
        return headers.keys.any { it.equals("range", ignoreCase = true) }
    }

    fun asPageHeaders(url: String, headers: Map<String, String>?): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        if (headers != null) out.putAll(headers)

        val originOrReferer = out.entries.firstOrNull { it.key.equals("Origin", ignoreCase = true) }?.value
            ?: out.entries.firstOrNull { it.key.equals("Referer", ignoreCase = true) }?.value
        val fromHost = originOrReferer?.let { Uri.parse(it).host } ?: return out
        val toHost = Uri.parse(url).host ?: return out

        out["Sec-Fetch-Site"] = when {
            fromHost == toHost -> "same-origin"
            rootSite(fromHost) == rootSite(toHost) -> "same-site"
            else -> "cross-site"
        }
        out["Sec-Fetch-Mode"] = "cors"
        out["Sec-Fetch-Dest"] = "empty"
        return out
    }

    fun isWholeMovie(url: String, headers: Map<String, String>?): Boolean = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            asPageHeaders(url, headers).forEach { (k, v) -> setRequestProperty(k, v) }
            setRequestProperty("Range", "bytes=0-0")
        }
        try {
            val range = conn.getHeaderField("Content-Range")
            val size = if (range != null && "/" in range) {
                range.substringAfterLast('/').trim().toLong()
            } else {
                conn.contentLengthLong
            }
            size > MIN_MOVIE_BYTES
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false)

    private fun rootSite(host: String): String {
        val parts = host.split('.')
        return if (parts.size < 2) host else "${parts[parts.size - 2]}.${parts.last()}"
    }
}
