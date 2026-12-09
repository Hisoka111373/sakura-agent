package com.sakura.agent

import android.content.Context
import android.provider.CalendarContract
import android.provider.ContactsContract
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Reads contacts and calendar events only after Android's runtime permission; nothing leaves the phone. */
object PhoneData {
    class Contact(val name: String, val number: String)

    /** Matches by name fragment; closest (shortest) names first. Blocking. */
    fun findContacts(context: Context, query: String): List<Contact> {
        val like = "%" + query.trim().replace("%", "").replace("_", "") + "%"
        val out = mutableListOf<Contact>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?", arrayOf(like), null
        )?.use { c ->
            while (c.moveToNext() && out.size < 20) out.add(Contact(c.getString(0).orEmpty(), c.getString(1).orEmpty()))
        }
        return out.distinctBy { it.number.filter(Char::isDigit) }.sortedBy { it.name.length }
    }

    fun digits(number: String): String = number.filter { it.isDigit() || it == '+' }

    /** Events overlapping [day] (offset in days from today), formatted for the chat. Blocking. */
    fun agenda(context: Context, dayOffset: Int): String {
        val zone = ZoneId.systemDefault()
        val start = ZonedDateTime.now(zone).toLocalDate().plusDays(dayOffset.toLong()).atStartOfDay(zone)
        val end = start.plusDays(1)
        val items = mutableListOf<Pair<Long, String>>()
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, start.toInstant().toEpochMilli())
        android.content.ContentUris.appendId(builder, end.toInstant().toEpochMilli())
        context.contentResolver.query(builder.build(),
            arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
            null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
            while (c.moveToNext() && items.size < 15) {
                val begin = c.getLong(1)
                val label = if (c.getInt(2) == 1) "Todo el día" else
                    Instant.ofEpochMilli(begin).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
                items.add(begin to "• $label  ${c.getString(0).orEmpty().ifBlank { "(sin título)" }}")
            }
        }
        val name = when (dayOffset) { 0 -> "hoy"; 1 -> "mañana"; 2 -> "pasado mañana"; else -> "ese día" }
        return if (items.isEmpty()) "No tienes eventos $name en tu calendario." else "Tu agenda de $name:\n" + items.joinToString("\n") { it.second }
    }
}
