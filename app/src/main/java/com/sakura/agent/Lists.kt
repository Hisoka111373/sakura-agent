package com.sakura.agent

import android.content.Context

/** Simple named lists (compras, pendientes...) stored only on this phone. */
object Lists {
    private const val PREFS = "sakura_lists"
    private val addRx = Regex("""\b(?:agrega|agregar|anade|anadir|pon|apunta|anota|mete)\s+(.{2,100}?)\s+(?:a|en)\s+(?:mi|la)\s+lista(?:\s+(?:de|del)\s+(.{2,40}))?$""")
    private val removeRx = Regex("""\b(?:quita|borra|elimina|saca|tacha)\s+(.{2,100}?)\s+de\s+(?:mi|la)\s+lista(?:\s+(?:de|del)\s+(.{2,40}))?$""")
    private val clearRx = Regex("""\b(?:borra|vacia|elimina|limpia)\s+(?:toda\s+)?(?:mi|la)\s+lista(?:\s+(?:de|del)\s+(.{2,40}))?$""")
    private val showRx = Regex("""^(?:muestrame |muestra |ver |dime |lee |abre |cual es |que hay en )?(?:mi|la) lista(?: (?:de|del) (.{2,40}))?$""")

    private fun slice(clean: String, g: MatchGroup?): String = g?.let { clean.substring(it.range.first, minOf(it.range.last + 1, clean.length)).trim().trim('.', ',', '!', '¿', '?') }.orEmpty()
    private fun listName(raw: String) = raw.ifBlank { "general" }.lowercase().take(40)

    fun parse(original: String): ChatAction? {
        val clean = original.trim()
        if (clean.length > 200) return null
        val t = Skills.normalized(clean).trimEnd('.', '!', '?', ' ')
        val body = clean.take(t.length)
        removeRx.find(t)?.let { return ChatAction.ListOp("remove", listName(slice(body, it.groups[2])), slice(body, it.groups[1])) }
        addRx.find(t)?.let { return ChatAction.ListOp("add", listName(slice(body, it.groups[2])), slice(body, it.groups[1])) }
        clearRx.find(t)?.let { return ChatAction.ListOp("clear", listName(slice(body, it.groups[1])), "") }
        showRx.find(t)?.let { return ChatAction.ListOp("show", listName(slice(body, it.groups[1])), "") }
        return null
    }

    fun items(context: Context, list: String): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(list, "").orEmpty().lines().filter { it.isNotBlank() }

    private fun save(context: Context, list: String, items: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(list, items.joinToString("\n")).apply()
    }

    fun add(context: Context, list: String, item: String): List<String> {
        val items = items(context, list)
        require(items.size < 200) { "La lista ya tiene 200 elementos." }
        val updated = items + item.replace('\n', ' ').take(100)
        save(context, list, updated); return updated
    }

    fun remove(context: Context, list: String, item: String): Pair<Boolean, List<String>> {
        val items = items(context, list)
        val hit = items.firstOrNull { it.equals(item, true) } ?: items.firstOrNull { it.contains(item, true) }
        val updated = if (hit == null) items else items - hit
        if (hit != null) save(context, list, updated)
        return (hit != null) to updated
    }

    fun clear(context: Context, list: String) = save(context, list, emptyList())

    fun render(list: String, items: List<String>) =
        if (items.isEmpty()) "Tu lista de $list está vacía." else "Lista de $list:\n" + items.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
}
