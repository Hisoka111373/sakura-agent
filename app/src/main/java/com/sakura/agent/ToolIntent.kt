package com.sakura.agent

/**
 * Lets the small local model pick a tool for requests the fixed phrases do not cover
 * («ponme música para estudiar»). The model only *proposes*; the proposal becomes a normal
 * [ChatAction], so it still goes through the same confirmation preview as typed commands.
 */
object ToolIntent {
    const val system = "Eres un clasificador. Responde SOLO un JSON de una línea, sin texto extra.\n" +
        "Herramientas: comando (reescribe lo que pide el usuario como una orden corta y clara que Sakura entiende), ninguna (charla normal).\n" +
        "Órdenes que Sakura entiende: busca X | busca fotos de X | descarga música X | descárgame un video de X | abre X | abre X y busca Y | clima en X | noticias de X | recuérdame en N minutos X | recuérdame a las H pm X | agrega X a mi lista de compras | mis recordatorios | temporizador de N minutos | alarma a las H | llama a X | dibuja X | resumen diario a las H.\n" +
        "Ejemplos:\n" +
        "ponme música para estudiar -> {\"tool\":\"comando\",\"arg\":\"descarga música para estudiar\"}\n" +
        "no me dejes olvidar las llaves en diez minutos -> {\"tool\":\"comando\",\"arg\":\"recuérdame en 10 minutos las llaves\"}\n" +
        "necesito comprar huevos -> {\"tool\":\"comando\",\"arg\":\"agrega huevos a mi lista de compras\"}\n" +
        "cómo estará el tiempo en Cali -> {\"tool\":\"comando\",\"arg\":\"clima en Cali\"}\n" +
        "enséñame fotos de montañas -> {\"tool\":\"comando\",\"arg\":\"busca fotos de montañas\"}\n" +
        "necesito la calculadora -> {\"tool\":\"comando\",\"arg\":\"abre la calculadora\"}\n" +
        "cuéntame un chiste -> {\"tool\":\"ninguna\",\"arg\":\"\"}"

    /** GBNF: the local model can only answer with one of these tools and a short single-line argument. */
    const val grammar = "root ::= \"{\\\"tool\\\":\\\"\" tool \"\\\",\\\"arg\\\":\\\"\" arg \"\\\"}\"\n" +
        "tool ::= \"comando\" | \"buscar\" | \"video\" | \"abrir_app\" | \"abrir_apk\" | \"fotos\" | \"musica\" | \"dibujar\" | \"ninguna\"\n" +
        "arg ::= [^\"\\\\\\x00-\\x1f]{0,120}\n"

    private val cues = listOf(
        "ponme", "pon ", "reproduce", "quiero ver", "quiero escuchar", "quiero oir", "llevame", "necesito ",
        "muestrame", "ensename", "encuentra", "encuentrame", "donde compro", "donde queda", "precio de", "cuanto cuesta",
        "recuerda", "recuerdame", "avisame", "no me dejes", "agrega", "anota", "apunta", "despiertame", "llama", "escribele", "mandale",
        "necesito comprar", "tengo que", "tiempo en", "como estara", "temperatura", "resumen",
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
            "comando" -> if (arg.length >= 3) ChatRouter.detect(arg) else null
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
