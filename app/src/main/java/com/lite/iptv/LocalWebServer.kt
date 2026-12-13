package com.lite.iptv

import android.content.Context
import android.net.wifi.WifiManager
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.Locale

class LocalWebServer(private val onUrlReceived: (String) -> Unit) {
    private var serverSocket: ServerSocket? = null
    @Volatile private var running = false

    fun start(context: Context): String? {
        return try {
            serverSocket = ServerSocket(8080)
            running = true
            Thread {
                while (running) {
                    try {
                        val client = serverSocket?.accept() ?: break
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val requestLine = reader.readLine() ?: ""
                        var contentLength = 0
                        var line: String?
                        while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {
                            if (line!!.lowercase(Locale.US).startsWith("content-length:")) {
                                contentLength = line!!.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                        }

                        if (requestLine.startsWith("POST") && contentLength > 0) {
                            val bodyChars = CharArray(contentLength)
                            reader.read(bodyChars, 0, contentLength)
                            val body = String(bodyChars)
                            val rawUrl = body.substringAfter("url=", "").substringBefore("&")
                            val decoded = URLDecoder.decode(rawUrl, "UTF-8").trim()
                            if (decoded.isNotEmpty()) {
                                onUrlReceived(decoded)
                            }
                        }

                        val html = """
                            <html><body style="font-family:sans-serif;padding:20px;background:#111;color:#fff">
                            <h2>LiteIPTV Playlist Loader</h2>
                            <form method="POST">
                            <input name="url" placeholder="Paste .m3u or .m3u8 URL here" style="width:100%;padding:12px;font-size:16px"/><br><br>
                            <button type="submit" style="padding:12px 24px;font-size:16px;background:#2563EB;color:#fff;border:none">Load on TV</button>
                            </form></body></html>
                        """.trimIndent()

                        val out = PrintWriter(client.getOutputStream(), true)
                        out.print("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: ${html.length}\r\n\r\n$html")
                        out.flush()
                        client.close()
                    } catch (_: Exception) { }
                }
            }.start()
            "http://${getLocalIp(context)}:8080"
        } catch (_: Exception) {
            null
        }
    }

    fun stop() {
        running = false
        try {
            serverSocket?.close()
        } catch (_: Exception) { }
        serverSocket = null
    }

    private fun getLocalIp(context: Context): String {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val ip = wm?.connectionInfo?.ipAddress ?: 0
        return String.format(
            Locale.US, "%d.%d.%d.%d",
            ip and 0xff, ip shr 8 and 0xff, ip shr 16 and 0xff, ip shr 24 and 0xff
        )
    }
}
