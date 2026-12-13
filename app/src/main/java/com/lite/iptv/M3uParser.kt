package com.lite.iptv

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class Channel(val name: String, val url: String)

object M3uParser {
    private const val MAX_CHANNELS = 500

    fun fetchAndParse(m3uUrl: String): List<Channel> {
        val channels = ArrayList<Channel>(100)
        var connection: HttpURLConnection? = null
        try {
            val url = URL(m3uUrl.trim())
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "LiteIPTV/1.0")
            }

            BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                var currentName: String? = null
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val trimmed = line?.trim() ?: continue
                    if (trimmed.isEmpty()) continue

                    if (trimmed.startsWith("#EXTINF:")) {
                        val commaIndex = trimmed.lastIndexOf(',')
                        currentName = if (commaIndex != -1 && commaIndex + 1 < trimmed.length) {
                            trimmed.substring(commaIndex + 1).trim()
                        } else {
                            "Channel ${channels.size + 1}"
                        }
                    } else if (!trimmed.startsWith("#")) {
                        val title = currentName ?: "Channel ${channels.size + 1}"
                        channels.add(Channel(title, trimmed))
                        currentName = null
                        if (channels.size >= MAX_CHANNELS) break
                    }
                }
            }
        } finally {
            connection?.disconnect()
        }
        return channels
    }
}
