package com.sakura.agent

import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** More instant offline answers: countdowns, weekday of a date, random choice, password, age. Input is already normalized. */
object QuickExtras {
    private val es = Locale("es", "CO")
    private val months = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
    private val fixed = mapOf("navidad" to (12 to 25), "nochebuena" to (12 to 24), "ano nuevo" to (1 to 1), "fin de ano" to (12 to 31),
        "san valentin" to (2 to 14), "halloween" to (10 to 31), "dia de la independencia" to (7 to 20))

    fun answer(t: String, now: ZonedDateTime, random: java.util.Random = SecureRandom()): String? =
        countdown(t, now.toLocalDate()) ?: weekday(t, now.toLocalDate()) ?: choice(t, random) ?: password(t, random) ?: age(t, now.toLocalDate())

    private fun nextOccurrence(today: LocalDate, month: Int, day: Int): LocalDate {
        var d = LocalDate.of(today.year, month, day)
        if (d.isBefore(today)) d = d.plusYears(1)
        return d
    }

    private fun parseDate(t: String, today: LocalDate): Pair<LocalDate, String>? {
        for ((name, md) in fixed) if (Regex("""\b$name\b""").containsMatchIn(t)) return nextOccurrence(today, md.first, md.second) to name
        val m = Regex("""\b(?:el\s+)?(\d{1,2})\s+de\s+([a-z]+)(?:\s+(?:de|del)\s+(\d{4}))?""").find(t) ?: return null
        val month = months.indexOf(m.groupValues[2]) + 1
        if (month == 0) return null
        val day = m.groupValues[1].toInt()
        return try {
            val year = m.groupValues[3].toIntOrNull()
            val d = if (year != null) LocalDate.of(year, month, day) else nextOccurrence(today, month, day)
            d to "el $day de ${months[month - 1]}" + (year?.let { " de $it" } ?: "")
        } catch (_: Exception) { null }
    }

    private fun countdown(t: String, today: LocalDate): String? {
        if (!Regex("""\b(?:cuantos dias (?:faltan|quedan|hay)|cuanto falta|cuantas semanas faltan)\b""").containsMatchIn(t)) return null
        val (date, label) = parseDate(t, today) ?: return null
        val days = ChronoUnit.DAYS.between(today, date)
        return when (days) {
            0L -> "¡Es hoy!"
            1L -> "Falta 1 día para $label (mañana)."
            else -> "Faltan $days días para $label" + if (days >= 14) " (unas ${days / 7} semanas)." else "."
        }
    }

    private fun weekday(t: String, today: LocalDate): String? {
        if (!Regex("""\bque dia (?:de la semana )?(?:cae|sera|fue|es)\b""").containsMatchIn(t) || Regex("""\bque dia es (?:hoy)?$""").containsMatchIn(t)) return null
        val (date, label) = parseDate(t, today) ?: return null
        val name = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, es)
        return "${label.replaceFirstChar { it.uppercase() }} (${date.format(DateTimeFormatter.ofPattern("d/MM/yyyy"))}) cae $name."
    }

    private fun choice(t: String, random: java.util.Random): String? {
        val m = Regex("""\b(?:elige|escoge|decide|selecciona)\s+(?:entre\s+|por mi\s+)?(.{3,160})$""").find(t) ?: return null
        val options = m.groupValues[1].split(Regex("""\s+o\s+|,|\s+y\s+""")).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (options.size < 2 || options.size > 12) return null
        return "Me quedo con: ${options[random.nextInt(options.size)]}."
    }

    private fun password(t: String, random: java.util.Random): String? {
        val m = Regex("""\b(?:genera|crea|dame|hazme)\s+(?:una\s+)?(?:contrasena|clave|password)(?:\s+(?:de|con)\s+(\d{1,2})\s+(?:caracteres|letras|digitos))?""").find(t) ?: return null
        val n = (m.groupValues[1].toIntOrNull() ?: 16).coerceIn(8, 40)
        val sets = listOf("abcdefghijkmnopqrstuvwxyz", "ABCDEFGHJKLMNPQRSTUVWXYZ", "23456789", "!@#$%&*?-_")
        val all = sets.joinToString("")
        val chars = MutableList(n) { if (it < sets.size) sets[it][random.nextInt(sets[it].length)] else all[random.nextInt(all.length)] }
        chars.shuffle(random)
        return "Contraseña: ${chars.joinToString("")}\nSe generó en tu teléfono y no se guarda ni se envía. Cópiala ahora."
    }

    private fun age(t: String, today: LocalDate): String? {
        val m = Regex("""\bcuantos anos (?:tiene|tengo|cumple)\b.*?\b(?:nacio|nacido|nacida)?\b.*?(\d{1,2})\s+de\s+([a-z]+)\s+(?:de|del)\s+(\d{4})""").find(t)
            ?: Regex("""\bnaci el (\d{1,2}) de ([a-z]+) (?:de|del) (\d{4})""").find(t) ?: return null
        val month = months.indexOf(m.groupValues[2]) + 1
        if (month == 0) return null
        return try {
            val born = LocalDate.of(m.groupValues[3].toInt(), month, m.groupValues[1].toInt())
            if (born.isAfter(today)) return null
            val years = ChronoUnit.YEARS.between(born, today)
            "Son $years años (${ChronoUnit.DAYS.between(born, today)} días vividos)."
        } catch (_: Exception) { null }
    }
}
