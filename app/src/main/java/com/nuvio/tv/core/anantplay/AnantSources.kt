package com.nuvio.tv.core.anantplay

import org.json.JSONObject

data class AnantSource(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val type: String = "",
    val url: String = "",
    val languages: String = "",
    val index: String = "",
    val adult: Boolean = false,
    val isDefault: Boolean = false
) {
    fun isKnown(): Boolean = type in KNOWN_TYPES

    companion object {
        const val DEFAULT_INDEX = "https://raw.githubusercontent.com/AnantPlay/index/main/index.json"
        const val TYPE_SITES = "sites"
        const val TYPE_PLAYLIST = "playlist"
        const val TYPE_DEEPLINKS = "deeplinks"
        const val TYPE_EVENTS = "events"

        private val KNOWN_TYPES = setOf(TYPE_SITES, TYPE_PLAYLIST, TYPE_DEEPLINKS, TYPE_EVENTS)
        private val HTTP_URL = Regex("(?i)https?://.+")

        fun fromJson(o: JSONObject, indexUrl: String? = null): AnantSource {
            val url = o.optString("url").trim()
            return AnantSource(
                id = o.optString("id", url),
                name = o.optString("name"),
                description = o.optString("description"),
                type = o.optString("type"),
                url = url,
                languages = o.optString("languages").trim(),
                index = indexUrl ?: o.optString("index"),
                adult = o.optBoolean("adult"),
                isDefault = o.optBoolean("default")
            )
        }

        fun parseIndex(text: String, indexUrl: String): List<AnantSource> {
            val out = mutableListOf<AnantSource>()
            val seen = mutableSetOf<String>()
            val trimmed = text.trim()

            if (trimmed.startsWith("{")) {
                runCatching {
                    val arr = JSONObject(trimmed).getJSONArray("sources")
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val src = fromJson(obj, indexUrl)
                        if (HTTP_URL.matches(src.url) && seen.add(src.url)) {
                            out.add(src)
                        }
                    }
                }
                return out
            }

            for (rawLine in trimmed.split("\n")) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split("|", limit = 3)
                if (parts.size < 2) continue
                val label = parts[0].trim()
                val url = parts[1].trim()
                if (!HTTP_URL.matches(url) || !seen.add(url)) continue

                when {
                    label == "@deeplinks" -> out.add(
                        AnantSource(id = url, url = url, type = TYPE_DEEPLINKS, index = indexUrl, isDefault = true)
                    )
                    label.startsWith("@") -> continue
                    else -> out.add(
                        AnantSource(
                            id = url,
                            name = label,
                            url = url,
                            type = TYPE_PLAYLIST,
                            index = indexUrl,
                            adult = parts.size > 2 && parts[2].trim() == "18",
                            isDefault = true
                        )
                    )
                }
            }
            return out
        }
    }
}
