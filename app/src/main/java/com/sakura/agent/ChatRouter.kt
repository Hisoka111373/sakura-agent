package com.sakura.agent

/** Deterministic chat routing: turns natural language into a supervised, confirmable tool proposal. */
sealed class ChatAction {
    data class Search(val query: String, val video: Boolean = false) : ChatAction()
    data class GithubRead(val owner: String, val repo: String, val path: String, val branch: String = "main") : ChatAction()
    data class GithubEdit(val owner: String, val repo: String, val path: String, val find: String,
                          val replacement: String, val message: String, val branch: String = "main") : ChatAction()
    data class DownloadModel(val file: String) : ChatAction()
    data class OpenApp(val alias: String) : ChatAction()
    data class OpenAppQuery(val name: String) : ChatAction()
    data class OpenAndSearch(val app: String, val query: String, val kind: String) : ChatAction()
    object OpenApk : ChatAction()
    data class WeatherAt(val city: String) : ChatAction()
    data class ImageSearch(val query: String, val browser: Boolean = false) : ChatAction()
    data class BrowserSearch(val query: String) : ChatAction()
    data class Remind(val text: String, val at: Long) : ChatAction()
    data class RemindList(val clear: Boolean = false) : ChatAction()
    data class MediaFetch(val kind: String, val query: String) : ChatAction()
    data class ListOp(val op: String, val list: String, val item: String) : ChatAction()
    data class DailyBrief(val hour: Int, val minute: Int) : ChatAction()
    data class MessageTo(val name: String, val text: String, val via: String) : ChatAction()
    data class CallContact(val name: String) : ChatAction()
    data class CalendarRead(val dayOffset: Int) : ChatAction()
    data class CalendarAdd(val title: String, val startMillis: Long) : ChatAction()
    object Briefing : ChatAction()
    data class News(val topic: String) : ChatAction()
    data class Image(val prompt: String, val orientation: String = "square") : ChatAction()
    object ImageAgain : ChatAction()
    data class Device(val kind: String, val value: String) : ChatAction()
    data class MemoryNote(val text: String) : ChatAction()
}

object ChatRouter {
    // Detection uses accent-free lowercase text; extracted values keep the user's original case
    // because GitHub paths, commit messages and search queries are case-sensitive.
    private val searchCue = Regex("""(?:^|\b)(busca|buscar|buscame|busqueda|investiga|noticias de|que es|como se hace|busca en youtube|video de)\b""", RegexOption.IGNORE_CASE)
    private val searchPrefix = Regex("""^(?:buscame|buscar|busca|b[uú]squeda(?:\s+de)?|investiga|noticias de|que es|qu[eé] es|c[oó]mo se hace|video de)\s+""", RegexOption.IGNORE_CASE)
    private val repoPath = Regex("""(?<path>[\w./-]+\.[A-Za-z0-9]{1,6})\s+(?:de|en|del repo(?:sitorio)?)\s+(?<owner>[A-Za-z0-9_.-]+)/(?<repo>[A-Za-z0-9_.-]+)(?:\s+(?:@|en rama)\s+(?<branch>[\w./-]+))?""", RegexOption.IGNORE_CASE)
    private val editCue = Regex("""(?:cambia|reemplaza|modifica|sustituye)\s+(?:el texto\s+)?[«"']?(?<find>[^"']{2,300})[»"']?\s+(?:por|a|con)\s+[«"']?(?<replacement>[^"']{1,300})[»"']?\s+en\s+(?<rest>.+)""", RegexOption.IGNORE_CASE)
    private val downloadCue = Regex("""(?:descarga|baja|instala modelo)\s+(?:el modelo\s+)?(?<name>[\w.-]+(?:\s+[\w.-]+){0,3})""", RegexOption.IGNORE_CASE)
    private val readCue = Regex("""(?:lee|muestra|ver|abre|muéstrame|muestrame)\s+(?:el\s+)?(?:archivo\s+|código\s+)?""", RegexOption.IGNORE_CASE)
    private val noteCue = Regex("""(?:^|\b)(recuerda|guarda nota|anota)\s+(.+)""", RegexOption.IGNORE_CASE)
    private val notePrefix = Regex("""(?:^|\b)(recuerda|guarda nota|anota)\s+""", RegexOption.IGNORE_CASE)
    private val openAndSearchCue = Regex("""^(?:abre|abrir|inicia|lanza|ejecuta)\s+(?:la\s+|el\s+|los\s+|las\s+|mi\s+)?(?<app>.+?)\s+y\s+(?:busca|b[uú]scame|buscar)\s+(?<query>.+)$""", RegexOption.IGNORE_CASE)
    private val openCue = Regex("""^(?:abre|abrir|inicia|lanza|ejecuta)\s+(?<app>.+)$""", RegexOption.IGNORE_CASE)
    private val leadingArticle = Regex("""^(?:la|el|los|las|mi|mis|un|una)\s+""", RegexOption.IGNORE_CASE)

    private val apkWord = Regex("""\bapks?\b""")
    private val apkVerb = Regex("""\b(?:abre|abrir|abreme|abrela|abrelo|instala|instalar|instalame|ejecuta|lanza|corre|pon|quiero|necesito|puedes|podrias|ayudame)\b""")

    fun detect(input: String): ChatAction? {
        val original = input.trim()
        val text = Skills.normalized(original)
        if (text.isBlank() || original.length > 900) return null

        editCue.find(original)?.let { match ->
            val rest = match.groups["rest"]?.value.orEmpty()
            repoPath.find(rest)?.let { target ->
                val find = match.groups["find"]!!.value.trim()
                val replacement = match.groups["replacement"]!!.value.trim()
                return ChatAction.GithubEdit(
                    target.groups["owner"]!!.value, target.groups["repo"]!!.value, target.groups["path"]!!.value,
                    find, replacement,
                    "Sakura: ${find.take(40)} → ${replacement.take(40)}",
                    target.groups["branch"]?.value ?: "main")
            }
        }

        if (readIntent(text)) {
            repoPath.find(original)?.let { target ->
                return ChatAction.GithubRead(
                    target.groups["owner"]!!.value, target.groups["repo"]!!.value, target.groups["path"]!!.value,
                    target.groups["branch"]?.value ?: "main")
            }
        }

        downloadCue.find(text)?.let { match ->
            val wanted = match.groups["name"]!!.value.trim().lowercase().split(Regex("""\s+"""))
                .filter { it.length > 1 }.take(4)
            if (wanted.isNotEmpty()) {
                ModelCatalog.entries.firstOrNull { model ->
                    val haystack = "${model.title} ${model.file} ${model.category} ${model.repo}".lowercase()
                    wanted.all { it in haystack }
                }?.let { return ChatAction.DownloadModel(it.file) }
            }
        }

        if (apkWord.containsMatchIn(text) && apkVerb.containsMatchIn(text)) return ChatAction.OpenApk
        DeviceIntents.parse(text)?.let { return it }
        Reminders.parse(original)?.let { return it }
        DailyBrief.parse(original)?.let { return it }
        Lists.parse(original)?.let { return it }
        MediaSearch.parse(original)?.let { return it }
        ImageSearch.parse(original)?.let { return it }
        PhoneAssistant.parse(original)?.let { return it }
        Weather.city(original)?.let { return ChatAction.WeatherAt(it) }
        if (Regex("""^\W*(?:otra|otra mas|otra variacion|otra version|repitela|genera otra|dibuja otra|haz otra)\W*$""").matches(text)) return ChatAction.ImageAgain
        ModelRouter.imagePrompt(original)?.let { return ChatAction.Image(it, ModelRouter.orientation(original)) }

        // «abre YouTube y busca lofi» must win over the plain alias check.
        openAndSearchCue.find(original)?.let { match ->
            val app = cleanAppName(match.groups["app"]!!.value)
            val query = Skills.cleanQuery(match.groups["query"]!!.value)
            if (app.isNotBlank() && app.length <= 60 && query.isNotBlank()) {
                return ChatAction.OpenAndSearch(app, query.take(300), Skills.kindForApp(app))
            }
        }

        val app = ScreenPolicy.apps.entries.firstOrNull { (alias, _) ->
            Regex("""(?:^|\b)(abre|abrir|inicia|lanza)\s+${Regex.escape(alias)}(?:\b|$)""", RegexOption.IGNORE_CASE).containsMatchIn(original)
        }
        if (app != null) return ChatAction.OpenApp(app.key)

        openCue.find(original)?.let { match ->
            val app = cleanAppName(match.groups["app"]!!.value)
            if (app.isNotBlank() && app.length <= 60 && "://" !in app && !app.startsWith("www.", true)) {
                return ChatAction.OpenAppQuery(app)
            }
        }

        if (noteCue.containsMatchIn(text)) {
            val note = notePrefix.replace(original, "").trim()
            if (note.isNotBlank()) return ChatAction.MemoryNote(note.take(500))
        }

        if (searchCue.containsMatchIn(text)) {
            val query = Skills.cleanQuery(searchPrefix.replace(original, "")).take(300)
            if (query.isNotBlank()) return ChatAction.Search(query, Regex("youtube|video", RegexOption.IGNORE_CASE).containsMatchIn(text))
        }
        return null
    }

    private fun readIntent(text: String): Boolean =
        readCue.containsMatchIn(text) || Regex("""\bREADME\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)

    private fun cleanAppName(raw: String): String = leadingArticle
        .replace(raw.trim(), "")
        .trim()
        .trim('"', '\'', '«', '»', '.', ',', '!', '?', '¿', '¡')
        .take(60)

    fun summary(action: ChatAction): String = when (action) {
        is ChatAction.Search -> "buscar «${action.query.take(120)}»"
        is ChatAction.GithubRead -> "leer ${action.owner}/${action.repo}:${action.path}"
        is ChatAction.GithubEdit -> "editar ${action.owner}/${action.repo}:${action.path}"
        is ChatAction.DownloadModel -> "descargar ${action.file}"
        is ChatAction.OpenApp -> "abrir ${action.alias}"
        is ChatAction.OpenAppQuery -> "abrir ${action.name}"
        is ChatAction.OpenAndSearch -> "abrir ${action.app} y buscar «${action.query.take(80)}»"
        is ChatAction.OpenApk -> "elegir y abrir un APK"
        is ChatAction.Device -> DeviceIntents.describe(action)
        is ChatAction.WeatherAt -> "consultar el clima de ${action.city}"
        is ChatAction.ImageSearch -> "buscar fotos de ${action.query}"
        is ChatAction.BrowserSearch -> "buscar «${action.query}» en el navegador"
        is ChatAction.Remind -> "programar un recordatorio"
        is ChatAction.RemindList -> if (action.clear) "borrar recordatorios" else "ver recordatorios"
        is ChatAction.MediaFetch -> "buscar y descargar ${if (action.kind == "video") "un video" else "música"} de ${action.query}"
        is ChatAction.ListOp -> "lista de ${action.list}"
        is ChatAction.DailyBrief -> if (action.hour < 0) "quitar el resumen diario" else "resumen diario a las ${action.hour}:${"%02d".format(action.minute)}"
        is ChatAction.MessageTo -> "escribir a ${action.name} por ${action.via}"
        is ChatAction.CallContact -> "llamar a ${action.name}"
        is ChatAction.CalendarRead -> "leer tu agenda"
        is ChatAction.CalendarAdd -> "crear el evento «${action.title}»"
        is ChatAction.Briefing -> "resumen de tu día"
        is ChatAction.News -> "noticias ${action.topic}".trim()
        is ChatAction.ImageAgain -> "otra variación de la última imagen"
        is ChatAction.Image -> "generar una imagen: ${action.prompt.take(80)}"
        is ChatAction.MemoryNote -> "guardar nota"
    }
}
