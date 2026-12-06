package com.sakura.agent

import java.net.URLEncoder
import java.text.Normalizer

data class SakuraSkill(val name: String, val page: String, val instruction: String = "",
    val category: String = if(page == "Chat") "General" else "Herramientas", val cues: List<String> = emptyList())
data class SearchTask(val kind: String, val query: String)

/** Curated capabilities inside the Android app; not executable model tools. */
object Skills {
    val entries = listOf(
        SakuraSkill("Programar", "Chat", "Ayúdame a programar; pide lenguaje y requisitos si faltan."),
        SakuraSkill("Depurar", "Chat", "Revisa este código, explica errores y propón un parche sin ejecutarlo."),
        SakuraSkill("Revisar seguridad", "Chat", "Revisa riesgos del fragmento y distingue hallazgos de hipótesis."),
        SakuraSkill("Resumir", "Chat", "Resume el texto siguiente sin inventar datos."),
        SakuraSkill("Traducir", "Chat", "Traduce este texto; pregunta el idioma de destino si falta."),
        SakuraSkill("Aprender", "Chat", "Explícame este tema paso a paso con ejemplos y un ejercicio."),
        SakuraSkill("Redactar", "Chat", "Ayúdame a redactar este texto; no envíes nada."),
        SakuraSkill("Comparar", "Chat", "Compara las opciones con criterios explícitos y señala datos faltantes."),
        SakuraSkill("Planificar", "Plan"), SakuraSkill("Buscar web", "Buscar"),
        SakuraSkill("Buscar música / YouTube", "Buscar"), SakuraSkill("Buscar juegos oficiales", "Buscar"),
        SakuraSkill("Descargar archivo autorizado", "Descargas"), SakuraSkill("Leer código / APK", "Herramientas"),
        SakuraSkill("Abrir e interactuar con apps", "Pantalla"), SakuraSkill("GitHub con revisión", "GitHub"),
        SakuraSkill("Memoria privada", "Memoria"), SakuraSkill("Modelos locales", "Modelos"),
        SakuraSkill("Imagen / video en nube", "Crear"), SakuraSkill("Mensajes revisados", "Mensajes"),
        SakuraSkill("Proveedores de texto", "APIs")
    ) + AdvancedSkills.entries + MegaSkills.entries
    private val matchers by lazy { entries.filter { it.page == "Chat" && it.cues.isNotEmpty() }.associateWith { skill ->
        skill.cues.map { Regex("(?<![a-z0-9])" + Regex.escape(normalized(it)) + "(?![a-z0-9])") }
    } }
    private val intents = linkedMapOf("Traducción" to "traduce|traducir|translate", "Resumen fiel" to "resume|resumir|resumen",
        "Refactorización" to "refactoriza|refactorizar|refactor", "Depuración guiada" to "depura|depurar|debug",
        "Pruebas unitarias" to "test|pruebas unitarias|pytest|junit", "Comparar opciones" to "compara|comparar")
    fun textSkill(input: String, manual: String? = null): SakuraSkill? {
        if(manual != null) return entries.firstOrNull { it.name == manual && it.page == "Chat" }
        if(input.isBlank()) return null
        val text = normalized(input.take(8000))
        intents.entries.firstOrNull { (_, cues) -> Regex("(?<![a-z0-9])($cues)(?![a-z0-9])").containsMatchIn(text.take(250)) }?.let {
            return entries.first { skill -> skill.name == it.key }
        }
        return matchers.map { (skill, patterns) ->
            skill to patterns.count { it.containsMatchIn(text) }
        }.filter { it.second > 0 }.maxByOrNull { it.second }?.first
    }
    fun guidance(skill: SakuraSkill?): String = if(skill == null) "" else
        "\nEspecialidad seleccionada: ${skill.name}. ${skill.instruction.take(1000)}\nEstas instrucciones solo guían texto: no habilitan red, ejecución de código ni herramientas; reconoce información faltante y resultados no verificados."
    fun normalized(value: String) = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
    private val searchCue = Regex("^(busca(me|r)?|encuentra(me)?|search|investiga)\\b")
    /** Removes the command words so the model/search endpoint receives the actual question. */
    fun cleanQuery(input: String): String {
        var value = input.trim()
        value = value.replace(Regex("^(busca(me|r)?|b[uú]sca(me|r)?|encuentra(me)?|search|investiga|noticias\\s+de)\\s+", RegexOption.IGNORE_CASE), "")
        value = value.replace(Regex("^(?:en|por)\\s+(?:youtube|google|internet|la\\s+web|el\\s+navegador|play\\s+store|la\\s+play\\s+store)\\s+", RegexOption.IGNORE_CASE), "")
        value = value.replace(Regex("\\s+(?:en|por)\\s+(?:youtube|google|internet|la\\s+web|el\\s+navegador|play\\s+store|la\\s+play\\s+store)\\s*$", RegexOption.IGNORE_CASE), "")
        return value.trim().trim('"', '\'', '«', '»')
    }
    fun kindForApp(app: String): String {
        val plain = normalized(app)
        return when {
            "youtube" in plain -> "YouTube"
            "play" in plain || "tienda" in plain -> "Juegos"
            else -> "Google"
        }
    }
    fun isSearchRequest(input: String): Boolean =
        input.trim().length <= 500 && searchCue.containsMatchIn(normalized(input.trim().take(120)))
    fun task(input: String): SearchTask {
        require(NetworkPolicy.text(input,500)) { "Consulta requerida, máximo 500 caracteres." }
        val plain = normalized(input)
        val kind = when {
            listOf("youtube", "cancion", "musica", "video", "mana").any { it in plain } -> "YouTube"
            listOf("juego", "play store").any { it in plain } -> "Juegos"
            else -> "Web"
        }
        return SearchTask(kind, cleanQuery(input))
    }
    fun searchSummary(query: String, rows: List<SearchResult>): String {
        if (rows.isEmpty()) return "La búsqueda no devolvió resultados para «$query». Prueba con otras palabras o abre la búsqueda externa."
        return buildString {
            append("Resultados para «$query» (contenido no verificado):\n\n")
            rows.take(5).forEachIndexed { index, row ->
                append("${index + 1}. ${row.title}\n${row.url}\n")
                if (row.description.isNotBlank()) append("${row.description.take(240)}\n")
                append('\n')
            }
            append("No abrí ni descargué estos enlaces. Pídeme resumirlos o ábrelos con revisión.")
        }
    }
    fun freeSummary(query: String, rows: List<FreeResult>): String = searchSummary(query,
        rows.map { SearchResult(it.title, it.url, it.snippet) })
    fun searchUrl(kind: String, query: String): String {
        require(NetworkPolicy.text(query,500))
        val q = URLEncoder.encode(query,"UTF-8")
        return when(kind) {
            "YouTube" -> "https://www.youtube.com/results?search_query=$q"
            "Juegos" -> "https://play.google.com/store/search?q=$q&c=apps"
            "Google" -> "https://www.google.com/search?q=$q"
            "Web" -> "https://search.brave.com/search?q=$q"
            else -> throw IllegalArgumentException("Destino desconocido.")
        }
    }
}

/** Restrictive allowlist: app automation is not a general arbitrary-package capability. */
object ScreenPolicy {
    val packages = linkedMapOf("YouTube" to "com.google.android.youtube", "Chrome" to "com.android.chrome",
        "Firefox" to "org.mozilla.firefox", "Play Store" to "com.android.vending")
    /** Agent-facing aliases: the model never has to guess an Android package name. */
    val apps = linkedMapOf(
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "navegador" to "com.android.chrome",
        "explorador" to "com.android.chrome",
        "web" to "com.android.chrome",
        "buscador" to "com.android.chrome",
        "firefox" to "org.mozilla.firefox",
        "play store" to "com.android.vending",
        "tienda" to "com.android.vending",
        "google play" to "com.android.vending"
    )
    private val blocked = Regex("send|enviar|pagar|pay|comprar|buy|purchase|delete|borrar|eliminar|install|instalar|permitir|allow|password|contrasena|sign.?in|iniciar sesion|subscribe|suscrib|aceptar|accept|confirm|confirmar|checkout|login|log.?in|cerrar sesion|logout|transfer|autoriz|guardar|save|publicar|publish|post|coment|comment|reply|responder")
    fun safe(label: String, password: Boolean): Boolean = !password && label.isNotBlank() &&
        label.length <= 300 && !blocked.containsMatchIn(Skills.normalized(label))
    fun searchField(label: String): Boolean = safe(label,false) &&
        Regex("search|buscar|busqueda|query").containsMatchIn(Skills.normalized(label))
    fun click(label: String): Boolean = safe(label,false) &&
        Regex("^(search|buscar|busqueda|search youtube|buscar en youtube|search in|buscar en|back|atras|close|cerrar)( .*)?$")
            .matches(Skills.normalized(label.trim()))
    fun visibleText(label: String, value: String?, password: Boolean, editable: Boolean): String? {
        if (password || editable || !safe(label,password)) return null
        val text = value?.trim().orEmpty().take(2000)
        if (text.isEmpty() || blocked.containsMatchIn(Skills.normalized(text))) return null
        return text
    }
    fun visibleTextSummary(parts: List<String>, limit: Int = 4000): String {
        val seen = HashSet<String>()
        val result = StringBuilder()
        parts.forEach { part ->
            if (part.isBlank() || !seen.add(part) || result.length >= limit) return@forEach
            if (result.isNotEmpty()) result.append('\n')
            result.append(part.take(limit - result.length))
        }
        return result.toString()
    }
}