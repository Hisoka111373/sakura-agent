package com.sakura.agent

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Photo search inside Sakura through Openverse (openly licensed images, no key). Only the topic leaves the phone. */
object ImageSearch {
    class Photo(val title: String, val credit: String, val link: String, val path: String)

    private val photoRx = Regex("""\b(?:busca|buscame|encuentra|encuentrame|muestrame|ensename|trae|traeme|dame|quiero ver)\s+(?:unas?\s+|algunas\s+|varias\s+)?(?:fotos?|imagenes|imagen|fotografias)\s+(?:de|del|sobre|con)\s+(.{2,80})$""")
    private val browserTail = Regex("""\s+(?:en|con|usando)\s+(?:el\s+)?(?:navegador|explorador|chrome|google|internet)$""")
    private val browserRx = listOf(
        Regex("""\b(?:busca|buscame|investiga|googlea)\s+(.{2,80}?)\s+(?:en|con|usando)\s+(?:el\s+)?(?:navegador|explorador|chrome|google|internet)$"""),
        Regex("""\b(?:abre|abrir)\s+(?:el\s+)?(?:navegador|explorador|chrome)\s+(?:y\s+)?(?:busca|buscar|escribe|googlea)\s+(.{2,80})$"""),
        Regex("""^googlea\s+(.{2,80})$"""))

    private fun slice(clean: String, range: IntRange) = clean.substring(range.first, minOf(range.last + 1, clean.length)).trim()

    fun parse(original: String): ChatAction? {
        val clean = original.trim().trimEnd('?', '!', '.', ' ')
        val text = Skills.normalized(clean)
        if (text.length > 300) return null
        photoRx.find(text)?.let { m ->
            var q = slice(clean, m.groups[1]!!.range)
            val inBrowser = browserTail.containsMatchIn(Skills.normalized(q))
            if (inBrowser) q = q.dropLast(Skills.normalized(q).length - browserTail.replace(Skills.normalized(q), "").length).trim()
            if (q.length >= 2) return ChatAction.ImageSearch(q, inBrowser)
        }
        for (rx in browserRx) rx.find(text)?.let { m ->
            val q = slice(clean, m.groups[1]!!.range)
            if (q.length >= 2) return ChatAction.BrowserSearch(q)
        }
        return null
    }

    /** Blocking; call from Dispatchers.IO. Downloads up to [limit] thumbnails into the app's image folder. */
    fun fetch(context: Context, query: String, limit: Int = 4): List<Photo> {
        val json = ServiceHttp.json("GET", "https://api.openverse.org/v1/images/?q=" + URLEncoder.encode(query.take(80), "UTF-8") +
            "&page_size=8&mature=false", "api.openverse.org")
        val results = json.optJSONArray("results") ?: return emptyList()
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val out = mutableListOf<Photo>()
        for (i in 0 until results.length()) {
            if (out.size >= limit) break
            val r = results.optJSONObject(i) ?: continue
            val thumb = r.optString("thumbnail").takeIf { it.startsWith("https://") } ?: continue
            val bytes = try { download(thumb) } catch (_: Exception) { continue }
            val file = File(dir, "search_${stamp}_$i." + if (bytes[1] == 0x50.toByte()) "png" else "jpg")
            file.writeBytes(bytes)
            val creator = r.optString("creator").ifBlank { "autor desconocido" }
            val license = (r.optString("license").uppercase() + " " + r.optString("license_version")).trim()
            out.add(Photo(r.optString("title").ifBlank { query }.take(80), "$creator · CC $license".take(90),
                r.optString("foreign_landing_url").takeIf { it.startsWith("https://") } ?: "", file.absolutePath))
        }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(30)?.forEach { it.delete() }
        return out
    }

    private fun download(url: String): ByteArray {
        val uri = NetworkPolicy.https(url)
        val conn = URL(uri.toString()).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000; conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", "SakuraAgent/0.17")
        try {
            require(conn.responseCode in 200..299) { "HTTP ${conn.responseCode}" }
            val bytes = conn.inputStream.use { it.readBytes() }
            require(bytes.size in 9..2_500_000 && ImageGen.isImage(bytes)) { "no es una imagen válida" }
            return bytes
        } finally { conn.disconnect() }
    }
}
