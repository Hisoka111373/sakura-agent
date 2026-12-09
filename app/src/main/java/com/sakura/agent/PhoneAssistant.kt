package com.sakura.agent

import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

/** Pure parsing for contacts, messages and calendar requests (JVM-testable). */
object PhoneAssistant {
    private val callRx = Regex("""\b(?:llama|llamar|llamale|marcale|llamame a)\s+(?:a\s+|al\s+|a la\s+)?([^\d+].{1,39})$""")
    private val msgRx = Regex("""\b(?:escribele|escribirle|mandale|enviale|dile|mandar mensaje)\s+(?:un mensaje\s+)?(?:a\s+|al\s+|a la\s+)?(.{2,40}?)\s+(?:que|diciendo|:)\s+(.{1,300})$""")
    private val agendaRx = Regex("""\b(?:que tengo|que hay)\s+(?:para\s+|en mi agenda\s+|en el calendario\s+)?(hoy|manana|pasado manana)\b|\b(?:mi agenda|mis eventos|mi calendario)\b\s*(?:de\s+|para\s+)?(hoy|manana|pasado manana)?""")
    private val addRx = Regex("""\b(?:agenda|agendame|agendar|programa|programame|crea (?:un )?evento|recuerdame)\s+(.{3,120})$""")
    private val briefRx = Regex("""\b(?:resumen|briefing|panorama)\s+(?:de\s+)?(?:mi\s+)?(?:dia|manana|hoy)\b|\bque hay para hoy\b|\bdame mi resumen\b""")
    private val newsRx = Regex("""\b(?:noticias|titulares)\b(?:\s+(?:de|sobre|del|acerca de)\s+(.{2,40}))?\s*$""")

    fun parse(original: String): ChatAction? {
        val text = Skills.normalized(original.trim()).trimEnd('?', '!', '.', ' ')
        val clean = original.trim().trimEnd('?', '!', '.', ' ')
        if (text.length > 400) return null
        msgRx.find(text)?.let { m ->
            val via = if ("whatsapp" in text) "whatsapp" else "sms"
            val name = clean.substring(m.groups[1]!!.range.first, m.groups[1]!!.range.last + 1).replace(Regex("""(?i)\s*por whatsapp"""), "").trim()
            val body = clean.substring(m.groups[2]!!.range.first, minOf(m.groups[2]!!.range.last + 1, clean.length)).replace(Regex("""(?i)\s*por whatsapp$"""), "").trim()
            if (name.isNotBlank() && body.isNotBlank()) return ChatAction.MessageTo(name, body, via)
        }
        callRx.find(text)?.let { m ->
            val name = clean.substring(m.groups[1]!!.range.first, minOf(m.groups[1]!!.range.last + 1, clean.length)).trim()
            if (name.isNotBlank()) return ChatAction.CallContact(name)
        }
        if (briefRx.containsMatchIn(text)) return ChatAction.Briefing
        agendaRx.find(text)?.let { m ->
            val day = when (m.groupValues[1].ifBlank { m.groupValues[2] }) { "manana" -> 1; "pasado manana" -> 2; else -> 0 }
            return ChatAction.CalendarRead(day)
        }
        addRx.find(text)?.let { m ->
            val rest = clean.substring(m.groups[1]!!.range.first, minOf(m.groups[1]!!.range.last + 1, clean.length))
            val when_ = whenOf(Skills.normalized(rest), ZonedDateTime.now())
            if (when_ != null) return ChatAction.CalendarAdd(titleOf(rest), when_.toInstant().toEpochMilli())
        }
        newsRx.find(text)?.let { m ->
            val topic = m.groups[1]?.let { clean.substring(it.range.first, minOf(it.range.last + 1, clean.length)).trim() }.orEmpty()
            return ChatAction.News(if (topic.lowercase() in setOf("hoy", "ahora", "el dia", "este momento")) "" else topic)
        }
        return null
    }

    private val days = mapOf("lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY, "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY, "viernes" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY, "domingo" to DayOfWeek.SUNDAY)
    private val timeRx = Regex("""\ba las?\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|de la manana|de la tarde|de la noche)?""")
    private val dayRx = Regex("""\b(hoy|pasado manana|manana|lunes|martes|miercoles|jueves|viernes|sabado|domingo)\b""")

    /** Date and time from Spanish words (normalized text); null when neither a day nor a time is present. */
    fun whenOf(text: String, now: ZonedDateTime): ZonedDateTime? {
        val day = dayRx.find(text)?.value
        val time = timeRx.find(text)
        if (day == null && time == null) return null
        var date = now.toLocalDate()
        when (day) {
            "manana" -> date = date.plusDays(1)
            "pasado manana" -> date = date.plusDays(2)
            null, "hoy" -> Unit
            else -> { val target = days.getValue(day); var d = date.plusDays(1); while (d.dayOfWeek != target) d = d.plusDays(1); date = d }
        }
        var hour = 9; var minute = 0
        if (time != null) {
            hour = time.groupValues[1].toInt(); minute = time.groupValues[2].ifBlank { "0" }.toInt()
            val part = time.groupValues[3]
            if ((part == "pm" || part == "de la tarde" || part == "de la noche") && hour in 1..11) hour += 12
            if ((part == "am" || part == "de la manana") && hour == 12) hour = 0
            if (hour > 23 || minute > 59) return null
        }
        var result = date.atTime(hour, minute).atZone(now.zone ?: ZoneId.systemDefault())
        if (day == null && result.isBefore(now)) result = result.plusDays(1)
        return result
    }

    /** Event title: the sentence without the date/time words and filler like «una reunión». */
    fun titleOf(rest: String): String {
        val t = rest.replace(Regex("""(?i)\b(?:el\s+)?(?:hoy|pasado mañana|mañana|manana|lunes|martes|miércoles|miercoles|jueves|viernes|sábado|sabado|domingo)\b"""), " ")
            .replace(Regex("""(?i)\ba las?\s+\d{1,2}(?::\d{2})?\s*(?:am|pm|de la mañana|de la manana|de la tarde|de la noche)?"""), " ")
            .replace(Regex("""\s+"""), " ").trim().trim(',', '.', ' ')
        return t.ifBlank { "Evento de Sakura" }.replaceFirstChar { it.uppercase() }.take(80)
    }
}
