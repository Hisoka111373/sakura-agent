package com.sakura.agent

import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings

/** Phone actions that open the system's own screens (timer, alarm, dialer, maps, settings). */
object DeviceIntents {
    private val unitSeconds = mapOf("segundo" to 1, "segundos" to 1, "seg" to 1, "s" to 1,
        "minuto" to 60, "minutos" to 60, "min" to 60, "hora" to 3600, "horas" to 3600, "h" to 3600)
    private val timer = Regex("""\b(?:pon|ponme|programa|crea|inicia|activa)\s+(?:un\s+)?(?:temporizador|timer|cronometro)\s+(?:de|para)\s+(\d{1,4})\s*([a-z]+)""")
    private val alarm = Regex("""\b(?:pon|ponme|programa|crea|despiertame)\s+(?:una\s+)?(?:alarma\s+)?(?:para\s+)?(?:a\s+)?las?\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|de la manana|de la tarde|de la noche)?""")
    private val alarmWord = Regex("""\balarma\b|\bdespiertame\b""")
    private val call = Regex("""\b(?:llama|llamar|marca|marcar)\s+(?:al?\s+)?(\+?\d[\d\s-]{4,15}\d)\s*$""")
    private val maps = Regex("""\b(?:llevame a|como llego a|como llegar a|ruta a|navega a|navegar a|muestrame en el mapa|abre el mapa de)\s+(.{2,80})$""")
    private val settingsCue = Regex("""\b(?:abre|abrir|ve a|ir a|activa|enciende|apaga|desactiva)\s+(?:los\s+)?(?:ajustes\s+de\s+|configuracion\s+de\s+)?(wifi|bluetooth|pantalla|sonido|bateria|aplicaciones|ubicacion|gps)\b""")

    fun parse(text: String): ChatAction.Device? {
        timer.find(text)?.let { m ->
            val mult = unitSeconds[m.groupValues[2]] ?: return@let
            val secs = m.groupValues[1].toInt() * mult
            if (secs in 1..86400) return ChatAction.Device("timer", secs.toString())
        }
        if (alarmWord.containsMatchIn(text)) alarm.find(text)?.let { m ->
            var hour = m.groupValues[1].toInt(); val minute = m.groupValues[2].ifBlank { "0" }.toInt()
            val part = m.groupValues[3]
            if ((part == "pm" || part == "de la tarde" || part == "de la noche") && hour in 1..11) hour += 12
            if ((part == "am" || part == "de la manana") && hour == 12) hour = 0
            if (hour in 0..23 && minute in 0..59) return ChatAction.Device("alarm", "%02d:%02d".format(hour, minute))
        }
        call.find(text)?.let { return ChatAction.Device("call", it.groupValues[1].filter { c -> c.isDigit() || c == '+' }) }
        maps.find(text)?.let { return ChatAction.Device("maps", it.groupValues[1].trim()) }
        settingsCue.find(text)?.let { return ChatAction.Device("settings", it.groupValues[1]) }
        return null
    }

    fun describe(a: ChatAction.Device): String = when (a.kind) {
        "timer" -> "Temporizador de ${a.value.toInt() / 60} min ${a.value.toInt() % 60} s en la app de reloj."
        "alarm" -> "Alarma a las ${a.value} en la app de reloj."
        "call" -> "Abrir el marcador con ${a.value} (no llama solo: tú pulsas llamar)."
        "maps" -> "Buscar «${a.value}» en tu app de mapas."
        else -> "Abrir los ajustes de ${a.value}."
    }

    fun done(a: ChatAction.Device): String = when (a.kind) {
        "timer" -> "Listo, pedí el temporizador a Android."
        "alarm" -> "Listo, pedí la alarma de las ${a.value} a Android."
        "call" -> "Abrí el marcador con ${a.value}."
        "maps" -> "Abrí el mapa con «${a.value}»."
        else -> "Abrí los ajustes de ${a.value}. Android no deja que una app active estas opciones sola."
    }

    fun intent(a: ChatAction.Device): Intent = when (a.kind) {
        "timer" -> Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.value.toInt())
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Sakura").putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        "alarm" -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, a.value.substringBefore(':').toInt())
            .putExtra(AlarmClock.EXTRA_MINUTES, a.value.substringAfter(':').toInt()).putExtra(AlarmClock.EXTRA_MESSAGE, "Sakura")
        "call" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(a.value)))
        "maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(a.value)))
        else -> Intent(when (a.value) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "pantalla" -> Settings.ACTION_DISPLAY_SETTINGS
            "sonido" -> Settings.ACTION_SOUND_SETTINGS
            "bateria" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "aplicaciones" -> Settings.ACTION_APPLICATION_SETTINGS
            else -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
        })
    }
}
