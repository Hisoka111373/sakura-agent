package com.sakura.agent

import java.net.URLEncoder

/** Current weather and today's forecast from Open-Meteo (free, no key). Only the city name leaves the phone. */
object Weather {
    fun codeText(code: Int): String = when (code) {
        0 -> "despejado"; 1 -> "mayormente despejado"; 2 -> "parcialmente nublado"; 3 -> "nublado"
        45, 48 -> "con niebla"
        in 51..57 -> "con llovizna"
        in 61..67 -> "con lluvia"
        in 71..77 -> "con nieve"
        in 80..82 -> "con chubascos"
        85, 86 -> "con chubascos de nieve"
        in 95..99 -> "con tormenta"
        else -> "sin dato del cielo"
    }

    private val cue = Regex("""\b(?:clima|tiempo|temperatura|pronostico|va a llover|llovera|esta lloviendo)\s+(?:hoy\s+)?(?:en|de|para|por)\s+(.{2,60})$""")
    private val cue2 = Regex("""\bque (?:tiempo|clima|temperatura) (?:hace|hay|tiene)\s+(?:hoy\s+)?en\s+(.{2,60})$""")

    /** City name when the message asks for the weather somewhere, else null (normalized text in, original out). */
    fun city(original: String): String? {
        val t = Skills.normalized(original.trim().trimEnd('?', '!', '.'))
        val m = cue2.find(t) ?: cue.find(t) ?: return null
        val range = m.groups[1]!!.range
        return original.trim().trimEnd('?', '!', '.').substring(range.first, minOf(range.last + 1, original.trim().trimEnd('?', '!', '.').length))
            .trim().takeIf { it.length >= 2 }
    }

    /** Blocking; call from Dispatchers.IO. */
    fun fetch(city: String): String {
        val geo = ServiceHttp.json("GET", "https://geocoding-api.open-meteo.com/v1/search?name=" +
            URLEncoder.encode(city, "UTF-8") + "&count=1&language=es&format=json", "geocoding-api.open-meteo.com")
        val found = geo.optJSONArray("results")?.optJSONObject(0) ?: error("No encontré «$city». Prueba con otro nombre.")
        val place = listOf(found.optString("name"), found.optString("admin1"), found.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", ")
        val lat = found.getDouble("latitude"); val lon = found.getDouble("longitude")
        val data = ServiceHttp.json("GET", "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1", "api.open-meteo.com")
        val cur = data.getJSONObject("current"); val day = data.getJSONObject("daily")
        val max = day.getJSONArray("temperature_2m_max").getDouble(0); val min = day.getJSONArray("temperature_2m_min").getDouble(0)
        val rain = day.optJSONArray("precipitation_probability_max")?.optInt(0, -1) ?: -1
        return "$place: ${LocalTools.fmt(Math.round(cur.getDouble("temperature_2m")).toDouble())} °C " +
            "(sensación ${LocalTools.fmt(Math.round(cur.getDouble("apparent_temperature")).toDouble())} °C), ${codeText(cur.getInt("weather_code"))}. " +
            "Hoy entre ${LocalTools.fmt(Math.round(min).toDouble())} y ${LocalTools.fmt(Math.round(max).toDouble())} °C" +
            (if (rain >= 0) ", probabilidad de lluvia $rain %" else "") +
            ". Humedad ${cur.getInt("relative_humidity_2m")} %, viento ${LocalTools.fmt(Math.round(cur.getDouble("wind_speed_10m")).toDouble())} km/h. Fuente: Open-Meteo."
    }
}
