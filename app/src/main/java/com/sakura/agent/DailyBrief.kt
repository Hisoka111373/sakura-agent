package com.sakura.agent

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A daily good-morning notification built from data that is only on the phone (date, reminders, lists). */
object DailyBrief {
    private const val PREFS = "sakura_daily"
    private val onRx = Regex("""\b(?:resumen|briefing)\s+(?:diario|cada manana|todos los dias|todas las mananas)\b|\b(?:cada manana|todos los dias)\b.*\b(?:resumen|briefing)\b""")
    private val offRx = Regex("""\b(?:quita|cancela|desactiva|borra|apaga|elimina)\s+(?:el\s+|mi\s+)?(?:resumen|briefing)\s+(?:diario|de cada manana)\b""")
    private val timeRx = Regex("""\ba las?\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|de la manana|de la tarde|de la noche)?""")

    fun parse(original: String): ChatAction? {
        val t = Skills.normalized(original.trim())
        if (t.length > 160) return null
        if (offRx.containsMatchIn(t)) return ChatAction.DailyBrief(-1, 0)
        if (!onRx.containsMatchIn(t)) return null
        val m = timeRx.find(t) ?: return ChatAction.DailyBrief(7, 0)
        var hour = m.groupValues[1].toInt(); val minute = m.groupValues[2].ifBlank { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        val suffix = m.groupValues[3]
        if ((suffix == "pm" || suffix == "de la tarde" || suffix == "de la noche") && hour in 1..11) hour += 12
        if ((suffix == "am" || suffix == "de la manana") && hour == 12) hour = 0
        return ChatAction.DailyBrief(hour, minute)
    }

    fun nextTrigger(hour: Int, minute: Int, now: ZonedDateTime = ZonedDateTime.now()): Long {
        var at = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.toInstant().toEpochMilli()
    }

    private fun pending(context: Context) = PendingIntent.getBroadcast(context, 7001, Intent(context, DailyBriefReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun set(context: Context, hour: Int, minute: Int) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (hour < 0) {
            alarms.cancel(pending(context))
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("time").apply()
            return
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("time", "$hour:$minute").apply()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger(hour, minute), pending(context))
    }

    fun reschedule(context: Context) {
        val time = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("time", null) ?: return
        val parts = time.split(':')
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return
        set(context, h, m)
    }

    fun message(context: Context, now: ZonedDateTime = ZonedDateTime.now()): String {
        val date = now.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "CO")))
        val today = Reminders.pending(context).filter { ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(it.at), now.zone).toLocalDate() == now.toLocalDate() }
        val reminders = if (today.isEmpty()) "No tienes recordatorios para hoy." else "Hoy: " + today.joinToString("; ") { it.text }
        return "Buenos días 🌸 Hoy es $date. $reminders Toca para pedirme clima, noticias o tu agenda."
    }
}

class DailyBriefReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.notify(context, 7001, DailyBrief.message(context))
        DailyBrief.reschedule(context)
    }
}

/** Slows generation down when the phone is hot so it does not throttle or drain the battery. */
object Thermal {
    fun scaleFor(status: Int): Float = when {
        status >= 4 -> 0.35f   // CRITICAL and above
        status == 3 -> 0.5f    // SEVERE
        status == 2 -> 0.75f   // MODERATE
        else -> 1f
    }
    fun scale(context: Context): Float = try {
        scaleFor((context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).currentThermalStatus)
    } catch (_: Throwable) { 1f }
    fun tokens(base: Int, scale: Float): Int = if (scale >= 1f) base else (base * scale).toInt().coerceAtLeast(48).coerceAtMost(base)
}
