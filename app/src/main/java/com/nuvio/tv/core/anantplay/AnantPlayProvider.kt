package com.nuvio.tv.core.anantplay

import com.nuvio.tv.domain.model.Stream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object AnantPlayProvider {
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Mobile Safari/537.36"

    /**
     * Fetches an AnantPlay index JSON (or legacy text list) and returns parsed sources.
     */
    suspend fun fetchSources(indexUrl: String = AnantSource.DEFAULT_INDEX): List<AnantSource> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(indexUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", DEFAULT_UA)
                }
                try {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    AnantSource.parseIndex(body, indexUrl)
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(emptyList())
        }

    /**
     * Filters candidate stream hits through AnantSniffer and AnantLinkFilter,
     * returning Nuvio Stream objects ready for resultChannel.
     */
    suspend fun buildStreams(
        candidates: List<AnantSniffer.Hit>,
        sourceName: String,
        title: String? = null,
        checkReachability: Boolean = false
    ): List<Stream> = withContext(Dispatchers.IO) {
        candidates.mapNotNull { hit ->
            if (!AnantSniffer.isManifest(hit.url) && !AnantSniffer.maybeMovie(hit.url, hit.headers)) {
                return@mapNotNull null
            }
            if (AnantLinkFilter.isPanelOrAccount(hit.url)) return@mapNotNull null
            if (checkReachability && !AnantLinkFilter.isReachable(hit.url, hit.headers)) {
                return@mapNotNull null
            }
            hit.toNuvioStream(sourceName = sourceName, title = title)
        }
    }
}
