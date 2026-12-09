package com.sakura.agent

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.Notification
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Reminders: parsed from chat, stored on the phone only, delivered as a notification even when the app is closed. */
object Reminders {
    private const val CHANNEL = "sakura_reminders"
    private const val PREFS = "sakura_reminders"
    private val lead = """(?:recuerdame|recuerdeme|recordame|avisame|notificame)"""
    private val inRx = Regex("""\b$lead\s+(?:en|dentro de)\s+(\d{1,3})\s*(segundos?|seg|minutos?|min|horas?|h|dias?)\s+(?:de\s+|que\s+|para\s+|a\s+)?(.{2,200})$""")
    private val atRx = Regex("""\b$lead\s+(manana\s+)?(?:a\s+)?las?\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|de la manana|de la tarde|de la noche)?\s+(?:de\s+|que\s+|para\s+|a\s+)?(.{2,200})$""")
    private val listRx = Regex("""\b(?:mis recordatorios|que recordatorios tengo|lista de recordatorios|ver recordatorios)\b""")
    private val clearRx = Regex("""\b(?:borra|elimina|quita|cancela)\s+(?:todos\s+)?(?:mis\s+|los\s+)?recordatorios\b""")

    private fun slice(clean: String, r: IntRange) = clean.substring(r.first, minOf(r.last + 1, clean.length)).trim().trim('.', ',', '!', '¿', '?')

    fun parse(original: String, now: ZonedDateTime = ZonedDateTime.now()): ChatAction? {
        val clean = original.trim()
        if (clean.length > 300) return null
        val t = Skills.normalized(clean)
        if (clearRx.containsMatchIn(t)) return ChatAction.RemindList(true)
        if (listRx.containsMatchIn(t)) return ChatAction.RemindList(false)
        inRx.find(t)?.let { m ->
            val n = m.groupValues[1].toLong()
            val unit = m.groupValues[2]
            val seconds = when { unit.startsWith("seg") -> n; unit.startsWith("min") -> n * 60; unit.startsWith("h") -> n * 3600; else -> n * 86400 }
            if (seconds < 5 || seconds > 30L * 86400) return null
            val text = slice(clean, m.groups[3]!!.range)
            if (text.length >= 2) return ChatAction.Remind(text, now.toInstant().toEpochMilli() + seconds * 1000)
        }
        atRx.find(t)?.let { m ->
            var hour = m.groupValues[2].toInt()
            val minute = m.groupValues[3].ifBlank { "0" }.toInt()
            if (hour > 23 || minute > 59) return null
            val suffix = m.groupValues[4]
            val pm = suffix == "pm" || suffix == "de la tarde" || suffix == "de la noche"
            val am = suffix == "am" || suffix == "de la manana"
            if (pm && hour in 1..11) hour += 12
            if (am && hour == 12) hour = 0
            val text = slice(clean, m.groups[5]!!.range)
            if (text.length < 2) return null
            var at = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
            if (m.groupValues[1].isNotBlank()) at = at.plusDays(1)
            if (!at.isAfter(now)) {
                // No am/pm given: an hour like "5" that already passed today may mean the 12-hour-later one.
                val shifted = if (suffix.isBlank() && hour in 1..11) at.plusHours(12) else null
                at = if (shifted != null && shifted.isAfter(now)) shifted else at.plusDays(1)
            }
            return ChatAction.Remind(text, at.toInstant().toEpochMilli())
        }
        return null
    }

    data class Item(val id: Int, val at: Long, val text: String)

    private fun load(context: Context): List<Item> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("list", "").orEmpty().lineSequence().mapNotNull { line ->
            val p = line.split('\t', limit = 3)
            if (p.size == 3) p[0].toIntOrNull()?.let { id -> p[1].toLongOrNull()?.let { Item(id, it, p[2]) } } else null
        }.toList()

    private fun save(context: Context, items: List<Item>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("list", items.joinToString("\n") { "${it.id}\t${it.at}\t${it.text.replace('\n', ' ').replace('\t', ' ')}" }).apply()
    }

    fun pending(context: Context): List<Item> = load(context).filter { it.at > System.currentTimeMillis() - 60_000 }.sortedBy { it.at }

    fun add(context: Context, text: String, at: Long): Item {
        val items = load(context)
        require(items.size < 50) { "Ya tienes 50 recordatorios; borra algunos." }
        val item = Item(((System.currentTimeMillis() / 1000) % 1_000_000_000).toInt(), at, text.take(200))
        save(context, items + item)
        schedule(context, item)
        return item
    }

    fun remove(context: Context, id: Int) = save(context, load(context).filter { it.id != id })

    fun clear(context: Context): Int {
        val items = load(context)
        items.forEach { cancel(context, it) }
        save(context, emptyList())
        return items.size
    }

    private fun pendingIntent(context: Context, item: Item) = PendingIntent.getBroadcast(context, item.id,
        Intent(context, ReminderReceiver::class.java).putExtra("id", item.id).putExtra("text", item.text),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun schedule(context: Context, item: Item) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pendingIntent(context, item))
    }

    private fun cancel(context: Context, item: Item) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pendingIntent(context, item))
    }

    fun rescheduleAll(context: Context) {
        val now = System.currentTimeMillis()
        val items = load(context)
        items.filter { it.at > now }.forEach { schedule(context, it) }
        // Reminders missed while the phone was off are shown right away.
        items.filter { it.at <= now && now - it.at < 24 * 3600_000L }.forEach { notify(context, it.id, it.text) }
        save(context, items.filter { it.at > now })
    }

    fun format(at: Long): String =
        ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale("es", "CO")))

    fun notify(context: Context, id: Int, text: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Recordatorios de Sakura", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Sakura te recuerda 🌸")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(open).setAutoCancel(true).build()
        nm.notify(id, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val text = intent.getStringExtra("text").orEmpty().ifBlank { "Tienes un recordatorio." }
        Reminders.remove(context, id)
        Reminders.notify(context, id, text)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) { Reminders.rescheduleAll(context); DailyBrief.reschedule(context) }
    }
}

/** "Sakura, ..." / "oye Sakura ..." at the start of a spoken sentence is a call, not part of the request. */
object WakeWord {
    private val rx = Regex("""^\s*(?:(?:oye|hey|ey|hola|ok|okay)\s+)?sakura\b[\s,.:!¡-]*""", RegexOption.IGNORE_CASE)
    fun strip(spoken: String): String = rx.replace(spoken, "").trim().ifBlank { spoken.trim() }
}
