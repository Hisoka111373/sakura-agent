package com.sakura.agent

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Instant, offline, read-only answers (no model, no network, no confirmation needed). */
object LocalTools {
    fun answer(input: String, now: ZonedDateTime = ZonedDateTime.now()): String? {
        if (input.length > 160 || input.contains('\n')) return null
        val t = Skills.normalized(input.trim()).replace(',', '.')
        return time(t, now) ?: QuickExtras.answer(t, now) ?: chance(t) ?: percent(t) ?: convert(t) ?: calculate(t)
    }

    private fun time(t: String, now: ZonedDateTime): String? {
        val es = Locale("es", "CO")
        return when {
            Regex("""\bque hora (?:es|son)\b|\bhora actual\b""").containsMatchIn(t) ->
                "Son las ${now.format(DateTimeFormatter.ofPattern("h:mm a", es))}."
            Regex("""\bque dia es (?:hoy)?\b|\bfecha de hoy\b|\bque fecha es\b|\ba que fecha estamos\b""").containsMatchIn(t) ->
                "Hoy es ${now.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", es))}."
            else -> null
        }
    }

    private fun chance(t: String, random: kotlin.random.Random = kotlin.random.Random): String? {
        if (Regex("""\b(?:cara o (?:cruz|sello)|lanza (?:una )?moneda|tira (?:una )?moneda)\b""").containsMatchIn(t))
            return if (random.nextBoolean()) "Salió cara." else "Salió cruz."
        Regex("""\b(?:lanza|tira|tirame|lanzame)\s+(?:un|el)\s+dado(?:\s+de\s+(\d{1,3})\s+caras)?""").find(t)?.let { m ->
            val sides = m.groupValues[1].ifBlank { "6" }.toInt().coerceIn(2, 100)
            return "Salió ${random.nextInt(1, sides + 1)} (dado de $sides caras)."
        }
        Regex("""\bnumero (?:al azar|aleatorio)(?: entre (\d{1,9}) y (\d{1,9}))?""").find(t)?.let { m ->
            val a = m.groupValues[1].ifBlank { "1" }.toInt(); val b = m.groupValues[2].ifBlank { "100" }.toInt()
            val lo = minOf(a, b); val hi = maxOf(a, b)
            return "Tu número: ${random.nextInt(lo, hi + 1)} (entre $lo y $hi)."
        }
        return null
    }

    private fun percent(t: String): String? {
        val m = Regex("""(\d+(?:\.\d+)?)\s*%\s*de\s*(\d+(?:\.\d+)?)""").find(t) ?: return null
        val r = m.groupValues[1].toDouble() * m.groupValues[2].toDouble() / 100.0
        return "${m.groupValues[1]}% de ${m.groupValues[2]} es ${fmt(r)}."
    }

    private fun calculate(t: String): String? {
        var e = t
        for (p in listOf("cuanto es", "cuanto son", "cuanto da", "calculame", "calcula", "resuelve", "resultado de"))
            e = e.replace(p, " ")
        e = e.replace("multiplicado por", "*").replace("dividido entre", "/").replace("dividido por", "/")
            .replace("elevado a", "^").replace(" por ", "*").replace(" entre ", "/").replace(" mas ", "+")
            .replace(" menos ", "-").replace("×", "*").replace("÷", "/").replace("?", " ").replace("=", " ")
        e = Regex("""(?<=\d)\s*x\s*(?=\d)""").replace(e, "*").trim()
        if (e.length < 3 || !Regex("""^[0-9+\-*/^().\s]+$""").matches(e)) return null
        if (!e.any { it.isDigit() } || !Regex("""\d\s*[-+*/^]\s*[-(\d]|\)\s*[-+*/^]""").containsMatchIn(e)) return null
        return try {
            val value = Parser(e).run()
            if (value.isNaN() || value.isInfinite()) "Eso no se puede calcular (¿división entre cero?)."
            else "${e.replace(Regex("""\s+"""), " ")} = ${fmt(value)}"
        } catch (_: Exception) { null }
    }

    private class Parser(val s: String) {
        var i = 0
        fun run(): Double { val v = expr(); ws(); require(i == s.length); return v }
        private fun ws() { while (i < s.length && s[i] == ' ') i++ }
        private fun expr(): Double {
            var v = term()
            while (true) {
                ws()
                if (i < s.length && (s[i] == '+' || s[i] == '-')) { val op = s[i++]; val r = term(); v = if (op == '+') v + r else v - r }
                else return v
            }
        }
        private fun term(): Double {
            var v = pow()
            while (true) {
                ws()
                if (i < s.length && (s[i] == '*' || s[i] == '/')) { val op = s[i++]; val r = pow(); v = if (op == '*') v * r else v / r }
                else return v
            }
        }
        private fun pow(): Double {
            val b = unary(); ws()
            if (i < s.length && s[i] == '^') { i++; return Math.pow(b, pow()) }
            return b
        }
        private fun unary(): Double {
            ws()
            if (i < s.length && s[i] == '-') { i++; return -unary() }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            return atom()
        }
        private fun atom(): Double {
            ws()
            if (i < s.length && s[i] == '(') { i++; val v = expr(); ws(); require(i < s.length && s[i] == ')'); i++; return v }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start)
            return s.substring(start, i).toDouble()
        }
    }

    private data class Unit(val category: String, val factor: Double, val label: String)
    private val units: Map<String, Unit> = buildMap {
        fun add(cat: String, factor: Double, label: String, vararg names: String) = names.forEach { put(it, Unit(cat, factor, label)) }
        add("len", 1.0, "m", "m", "metro", "metros")
        add("len", 1000.0, "km", "km", "kilometro", "kilometros")
        add("len", 0.01, "cm", "cm", "centimetro", "centimetros")
        add("len", 0.001, "mm", "mm", "milimetro", "milimetros")
        add("len", 1609.344, "millas", "mi", "milla", "millas")
        add("len", 0.3048, "pies", "ft", "pie", "pies")
        add("len", 0.0254, "pulgadas", "in", "pulgada", "pulgadas")
        add("len", 0.9144, "yardas", "yd", "yarda", "yardas")
        add("mass", 1.0, "kg", "kg", "kilo", "kilos", "kilogramo", "kilogramos")
        add("mass", 0.001, "g", "g", "gramo", "gramos")
        add("mass", 0.45359237, "libras", "lb", "lbs", "libra", "libras")
        add("mass", 0.0283495, "onzas", "oz", "onza", "onzas")
        add("vol", 1.0, "L", "l", "litro", "litros")
        add("vol", 0.001, "mL", "ml", "mililitro", "mililitros")
        add("vol", 3.78541, "galones", "gal", "galon", "galones")
        add("temp", 1.0, "°C", "c", "celsius")
        add("temp", 1.0, "°F", "f", "fahrenheit")
        add("temp", 1.0, "K", "k", "kelvin")
    }

    private fun convert(t: String): String? {
        val m = Regex("""(-?\d+(?:\.\d+)?)\s*°?\s*([a-z]+)\s+(?:a|en|to)\s+°?([a-z]+)\b""").find(t) ?: return null
        val value = m.groupValues[1].toDouble()
        val from = units[m.groupValues[2]] ?: return null
        val to = units[m.groupValues[3]] ?: return null
        if (from.category != to.category) return null
        val result = if (from.category == "temp") {
            val celsius = when (m.groupValues[2]) { "f", "fahrenheit" -> (value - 32) * 5 / 9; "k", "kelvin" -> value - 273.15; else -> value }
            when (m.groupValues[3]) { "f", "fahrenheit" -> celsius * 9 / 5 + 32; "k", "kelvin" -> celsius + 273.15; else -> celsius }
        } else value * from.factor / to.factor
        return "${fmt(value)} ${from.label} = ${fmt(result)} ${to.label}"
    }

    internal fun fmt(d: Double): String =
        if (Math.abs(d) < 1e15 && d == Math.floor(d)) d.toLong().toString()
        else BigDecimal(d).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
