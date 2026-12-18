package com.example.autoiptv

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Repo {
    private const val PREFS = "iptv"
    private const val MAX_BYTES = 64 * 1024 * 1024

    @Volatile
    var channels: List<Channel> = emptyList()
        private set

    fun groups(): Map<String, List<Channel>> = channels.groupBy { it.group }

    fun savedUrl(c: Context): String =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("url", "") ?: ""

    /** Descarga y procesa la lista. Bloqueante: llamar fuera del hilo principal. */
    fun fetch(c: Context, url: String): List<Channel> {
        val text = download(url)
        val isDirectStream = !text.contains("#EXTINF") ||
            text.contains("#EXT-X-TARGETDURATION") || text.contains("#EXT-X-STREAM-INF")
        val list = if (isDirectStream) listOf(Channel("Canal", url, "Directo", null))
        else M3uParser.parse(text)
        if (list.isEmpty()) error("La lista está vacía")
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("url", url).apply()
        val cache = File(c.filesDir, "playlist.m3u")
        if (isDirectStream) cache.delete() else cache.writeText(text)
        channels = list
        return list
    }

    /** Para Android Auto: usa la caché local o, si no hay, la URL guardada. */
    fun ensureLoaded(c: Context): Boolean {
        if (channels.isNotEmpty()) return true
        val f = File(c.filesDir, "playlist.m3u")
        if (f.exists()) {
            val l = runCatching { M3uParser.parse(f.readText()) }.getOrDefault(emptyList())
            if (l.isNotEmpty()) { channels = l; return true }
        }
        val u = savedUrl(c)
        if (u.isBlank()) return false
        return runCatching { fetch(c, u); true }.getOrDefault(false)
    }

    private fun download(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "VLC/3.0.18 LibVLC/3.0.18")
        }
        conn.inputStream.use { ins ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                total += n
                if (total > MAX_BYTES) break
            }
            conn.disconnect()
            return out.toString("UTF-8")
        }
    }
}
