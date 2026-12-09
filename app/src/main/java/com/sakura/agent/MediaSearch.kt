package com.sakura.agent

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Finds openly licensed music (Openverse) and videos (Internet Archive, Creative Commons) and saves them to Music/Sakura or Movies/Sakura. */
object MediaSearch {
    class Saved(val title: String, val credit: String, val link: String, val uri: Uri, val mime: String)

    private val rx = Regex("""\b(busca|buscame|encuentra|encuentrame|descarga|descargame|bajame|baja|trae|traeme|dame)\s+(?:la\s+|una\s+|un\s+|el\s+|algo\s+de\s+|unas?\s+|unos?\s+)?(musica|cancion|canciones|audio|sonido|video|videos|clip)\s+(?:de|del|sobre|con|para)?\s*(.{2,80})$""")
    private val downloadVerbs = setOf("descarga", "descargame", "bajame", "baja", "trae", "traeme")

    private fun slice(clean: String, r: IntRange) = clean.substring(r.first, minOf(r.last + 1, clean.length)).trim().trim('.', ',', '!', '¿', '?')

    fun parse(original: String): ChatAction? {
        val clean = original.trim()
        if (clean.length > 200) return null
        val m = rx.find(Skills.normalized(clean)) ?: return null
        val kind = if (m.groupValues[2].startsWith("video") || m.groupValues[2] == "clip") "video" else "audio"
        // "busca videos de X" stays a normal video web search; only explicit download verbs fetch a video file.
        if (kind == "video" && m.groupValues[1] !in downloadVerbs) return null
        val q = slice(clean, m.groups[3]!!.range)
        return if (q.length >= 2) ChatAction.MediaFetch(kind, q) else null
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Blocking; call from Dispatchers.IO. Returns null when nothing usable was found. */
    fun fetch(context: Context, kind: String, query: String): Saved? =
        if (kind == "video") fetchVideo(context, query) else fetchAudio(context, query)

    private fun fetchAudio(context: Context, query: String): Saved? {
        val json = ServiceHttp.json("GET", "https://api.openverse.org/v1/audio/?q=${enc(query.take(80))}&page_size=8&mature=false", "api.openverse.org")
        val results = json.optJSONArray("results") ?: return null
        for (i in 0 until results.length()) {
            val r = results.optJSONObject(i) ?: continue
            val url = r.optString("url").takeIf { it.startsWith("https://") } ?: continue
            if (r.optLong("duration", 0) > 12 * 60_000L) continue
            val tmp = try { download(context, url, 15L * 1024 * 1024, "audio") } catch (_: Exception) { continue }
            val title = r.optString("title").ifBlank { query }.take(80)
            val creator = r.optString("creator").ifBlank { "autor desconocido" }
            val license = (r.optString("license").uppercase() + " " + r.optString("license_version")).trim()
            return store(context, tmp, "audio", title, "$creator · CC $license", r.optString("foreign_landing_url").takeIf { it.startsWith("https://") } ?: url)
        }
        return null
    }

    private fun fetchVideo(context: Context, query: String): Saved? {
        val q = "(${query.take(80)}) AND mediatype:movies AND licenseurl:*creativecommons*"
        val search = ServiceHttp.json("GET", "https://archive.org/advancedsearch.php?q=${enc(q)}&fl%5B%5D=identifier&fl%5B%5D=title&rows=5&output=json", "archive.org")
        val docs = search.optJSONObject("response")?.optJSONArray("docs") ?: return null
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val id = doc.optString("identifier").takeIf { it.matches(Regex("[A-Za-z0-9._-]{1,100}")) } ?: continue
            val meta = try { ServiceHttp.json("GET", "https://archive.org/metadata/$id", "archive.org") } catch (_: Exception) { continue }
            val files = meta.optJSONArray("files") ?: continue
            var pick: String? = null
            for (f in 0 until files.length()) {
                val file = files.optJSONObject(f) ?: continue
                val name = file.optString("name")
                val size = file.optString("size").toLongOrNull() ?: continue
                if (Regex("""(?i)\.(mp4|webm|ogv)$""").containsMatchIn(name) && size in 10_000..60L * 1024 * 1024) { pick = name; break }
            }
            val name = pick ?: continue
            val tmp = try { download(context, "https://archive.org/download/$id/" + name.split('/').joinToString("/") { enc(it).replace("+", "%20") }, 60L * 1024 * 1024, "video") } catch (_: Exception) { continue }
            val m = meta.optJSONObject("metadata")
            val creator = m?.optString("creator").orEmpty().ifBlank { "autor desconocido" }
            return store(context, tmp, "video", doc.optString("title").ifBlank { query }.take(80), "$creator · Creative Commons", "https://archive.org/details/$id")
        }
        return null
    }

    internal fun mimeFor(kind: String, head: ByteArray): Pair<String, String>? {
        fun at(off: Int, s: String) = head.size >= off + s.length && s.indices.all { head[off + it] == s[it].code.toByte() }
        return if (kind == "audio") when {
            at(0, "ID3") || (head.size > 1 && head[0] == 0xFF.toByte() && (head[1].toInt() and 0xE0) == 0xE0) -> "audio/mpeg" to "mp3"
            at(0, "OggS") -> "audio/ogg" to "ogg"
            at(0, "fLaC") -> "audio/flac" to "flac"
            at(0, "RIFF") && at(8, "WAVE") -> "audio/wav" to "wav"
            at(4, "ftyp") -> "audio/mp4" to "m4a"
            else -> null
        } else when {
            at(4, "ftyp") -> "video/mp4" to "mp4"
            head.size >= 4 && head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() && head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte() -> "video/webm" to "webm"
            at(0, "OggS") -> "video/ogg" to "ogv"
            else -> null
        }
    }

    /** Downloads into the cache with a hard size cap, following at most 3 HTTPS redirects that each pass the URL policy. */
    private fun download(context: Context, start: String, max: Long, kind: String): File {
        var url = start
        for (hop in 0..3) {
            val uri = NetworkPolicy.https(url)
            val conn = URL(uri.toString()).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000; conn.readTimeout = 45_000
            conn.setRequestProperty("User-Agent", "SakuraAgent/0.18")
            try {
                val code = conn.responseCode
                if (code in 301..308) { url = URL(URL(uri.toString()), conn.getHeaderField("Location") ?: error("Redirección vacía")).toString(); continue }
                require(code in 200..299) { "HTTP $code" }
                require(conn.contentLengthLong <= max) { "Archivo demasiado grande" }
                val file = File(context.cacheDir, "media_${System.nanoTime()}.tmp")
                var total = 0L
                try {
                    conn.inputStream.use { input -> file.outputStream().use { out ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            total += n; require(total <= max) { "Archivo demasiado grande" }
                            out.write(buf, 0, n)
                        }
                    } }
                    val head = file.inputStream().use { it.readNBytes(16) }
                    require(mimeFor(kind, head) != null) { "Formato no reconocido" }
                } catch (e: Exception) { file.delete(); throw e }
                return file
            } finally { conn.disconnect() }
        }
        error("Demasiadas redirecciones")
    }

    private fun store(context: Context, tmp: File, kind: String, title: String, credit: String, link: String): Saved {
        try {
            val (mime, ext) = mimeFor(kind, tmp.inputStream().use { it.readNBytes(16) })!!
            val safe = title.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifBlank { "sakura" }.take(60)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$safe.$ext")
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, if (kind == "video") "Movies/Sakura" else "Music/Sakura")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = if (kind == "video") MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values) ?: error("No se pudo crear el archivo en el teléfono.")
            try {
                resolver.openOutputStream(uri)!!.use { out -> tmp.inputStream().use { it.copyTo(out) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) { resolver.delete(uri, null, null); throw e }
            return Saved(title, credit, link, uri, mime)
        } finally { tmp.delete() }
    }
}
