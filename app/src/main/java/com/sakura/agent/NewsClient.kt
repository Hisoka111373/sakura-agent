package com.sakura.agent

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Top headlines from Google News RSS (title text only; nothing is opened or followed). */
object NewsClient {
    fun url(topic: String): String {
        val tail = "hl=es-419&gl=CO&ceid=CO:es-419"
        return if (topic.isBlank()) "https://news.google.com/rss?$tail"
        else "https://news.google.com/rss/search?q=" + URLEncoder.encode(topic.take(60), "UTF-8") + "&$tail"
    }

    fun titles(xml: String, limit: Int = 5): List<String> =
        Regex("""(?s)<item>.*?<title>(.*?)</title>""").findAll(xml).map { m ->
            m.groupValues[1].replace("<![CDATA[", "").replace("]]>", "")
                .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").trim()
        }.filter { it.isNotBlank() }.take(limit).toList()

    /** Blocking; call from Dispatchers.IO. */
    fun fetch(topic: String): List<String> {
        val uri = NetworkPolicy.https(url(topic))
        require(uri.host == "news.google.com")
        val conn = URL(uri.toString()).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false; conn.connectTimeout = 15_000; conn.readTimeout = 20_000
        conn.setRequestProperty("User-Agent", "SakuraAgent/0.16")
        try {
            require(conn.responseCode in 200..299) { "Noticias no disponibles (HTTP ${conn.responseCode})." }
            val xml = conn.inputStream.use { it.readBytes() }.take(600_000).toByteArray().toString(Charsets.UTF_8)
            return titles(xml).ifEmpty { error("No encontré titulares.") }
        } finally { conn.disconnect() }
    }
}
