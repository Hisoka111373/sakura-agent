package com.sakura.agent

/**
 * Lets the small local model pick a tool for requests the fixed phrases do not cover
 * («ponme música para estudiar»). The model only *proposes*; the proposal becomes a normal
 * [ChatAction], so it still goes through the same confirmation preview as typed commands.
 */
object ToolIntent {
    const val system = "Eres un clasificador. Responde SOLO un JSON de una línea, sin texto extra.\n" +
        "Herramientas: buscar (buscar en la web), video (buscar un vídeo o música), abrir_app (abrir una app instalada), abrir_apk (abrir o instalar un archivo APK), fotos (buscar fotos), musica (descargar música libre), dibujar (crear una imagen), ninguna (charla normal).\n" +
        "Ejemplos:\n" +
        "ponme música para estudiar -> {\"tool\":\"video\",\"arg\":\"música para estudiar\"}\n" +
        "quiero saber el clima de Bogotá -> {\"tool\":\"buscar\",\"arg\":\"clima de Bogotá\"}\n" +
        "necesito la calculadora -> {\"tool\":\"abrir_app\",\"arg\":\"calculadora\"}\n" +
        "quiero instalar un archivo apk -> {\"tool\":\"abrir_apk\",\"arg\":\"\"}\n" +
        "enséñame fotos de montañas -> {\"tool\":\"fotos\",\"arg\":\"montañas\"}\n" +
        "cuéntame un chiste -> {\"tool\":\"ninguna\",\"arg\":\"\"}"

    /** GBNF: the local model can only answer with one of these tools and a short single-line argument. */
    const val grammar = "root ::= \"{\\\"tool\\\":\\\"\" tool \"\\\",\\\"arg\\\":\\\"\" arg \"\\\"}\"\n" +
        "tool ::= \"buscar\" | \"video\" | \"abrir_app\" | \"abrir_apk\" | \"fotos\" | \"musica\" | \"dibujar\" | \"ninguna\"\n" +
        "arg ::= [^\"\\\\\\x00-\\x1f]{0,120}\n"

    private val cues = listOf(
        "ponme", "pon ", "reproduce", "quiero ver", "quiero escuchar", "quiero oir", "llevame", "necesito ",
        "muestrame", "ensename", "encuentra", "encuentrame", "donde compro", "donde queda", "precio de", "cuanto cuesta",
        "fotos de", "imagen de", "imagenes de", "dibuja", "clima", "pronostico", "ultimas noticias", "noticias", "tienes algo de", "lanza", "arranca", "descargar", "instalar"
    )

    /** Cheap gate so ordinary chat never pays for the extra classification call. */
    fun looksActionable(text: String): Boolean {
        if (text.length > 200 || text.contains('\n')) return false
        val t = Skills.normalized(text).trim()
        return cues.any { t.startsWith(it) || t.contains(" $it") }
    }

    private val toolRegex = Regex(""""tool"\s*:\s*"([a-z_]+)"""")
    private val argRegex = Regex(""""arg"\s*:\s*"([^"\\]{0,120})"""")

    /** Lenient on formatting, strict on content: unknown tool, empty argument or oversize → null. */
    fun parse(raw: String): ChatAction? {
        val start = raw.indexOf('{'); val end = raw.indexOf('}', start + 1)
        if (start < 0 || end < 0) return null
        val body = raw.substring(start, end + 1)
        val tool = toolRegex.find(body)?.groupValues?.get(1) ?: return null
        val arg = argRegex.find(body)?.groupValues?.get(1)?.trim().orEmpty()
        if (arg.any { it.code < 32 }) return null
        return when (tool) {
            "buscar" -> if (arg.length >= 2) ChatAction.Search(arg) else null
            "video" -> if (arg.length >= 2) ChatAction.Search(arg, video = true) else null
            "abrir_app" -> if (arg.length >= 2) ChatAction.OpenAppQuery(arg) else null
            "abrir_apk" -> ChatAction.OpenApk
            "fotos" -> if (arg.length >= 2) ChatAction.ImageSearch(arg) else null
            "musica" -> if (arg.length >= 2) ChatAction.MediaFetch("audio", arg) else null
            "dibujar" -> if (arg.length >= 2) ChatAction.Image(arg) else null
            else -> null
        }
    }
}
