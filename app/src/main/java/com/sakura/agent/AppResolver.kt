package com.sakura.agent

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** A launchable app visible through the manifest <queries> declaration. No QUERY_ALL_PACKAGES. */
data class InstalledApp(val label: String, val packageName: String, val activity: String = "")

/**
 * Pure name matching for installed apps. It only ranks names; it never launches anything.
 * Kept free of Android imports so the scoring rules can be tested on the JVM.
 */
object AppQuery {
    private val stop = setOf(
        "la", "el", "los", "las", "mi", "mis", "un", "una", "de", "del", "al",
        "app", "aplicacion", "por", "favor", "en"
    )

    fun words(value: String): List<String> = Skills.normalized(value)
        .replace(Regex("[^a-z0-9]+"), " ").trim().split(' ')
        .filter { it.isNotBlank() && it !in stop }

    fun score(query: String, app: InstalledApp): Int {
        val raw = Skills.normalized(query).trim()
        val q = words(query)
        if (q.isEmpty()) return 0
        val joined = q.joinToString(" ")
        val label = Skills.normalized(app.label).replace(Regex("[^a-z0-9]+"), " ").trim()
        val labelWords = label.split(' ').filter { it.isNotBlank() }
        val pkg = Skills.normalized(app.packageName)
        var score = 0
        if (app.packageName.equals(query.trim(), ignoreCase = true) || pkg == raw) score += 150
        ScreenPolicy.apps[joined]?.let { if (it == app.packageName) score += 120 }
        when {
            label == joined -> score += 100
            label.startsWith(joined) -> score += 70
            q.all { it in labelWords } -> score += 50
            q.all { label.contains(it) } -> score += 30
        }
        if (q.all { it in pkg }) score += 10
        return score
    }

    fun best(query: String, apps: List<InstalledApp>): InstalledApp? =
        apps.map { it to score(query, it) }.filter { it.second > 0 }.maxByOrNull { it.second }?.first

    fun suggestions(apps: List<InstalledApp>, limit: Int = 8): String =
        apps.map { it.label }.distinct().take(limit).joinToString(", ")
}

/** Android side: enumerate launcher activities and resolve a spoken name to one visible app. */
object AppResolver {
    fun installed(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            .filter { it.activityInfo.exported }
            .map { InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name) }
            .distinctBy { it.packageName }
            .sortedBy { Skills.normalized(it.label) }
    }

    fun resolve(context: Context, name: String): InstalledApp? {
        val apps = installed(context)
        val wanted = name.trim()
        if (wanted.isBlank()) return null
        apps.firstOrNull { it.packageName.equals(wanted, ignoreCase = true) }?.let { return it }
        ScreenPolicy.apps[Skills.normalized(wanted).trim()]?.let { pkg ->
            apps.firstOrNull { it.packageName == pkg }?.let { return it }
        }
        return AppQuery.best(wanted, apps)
    }

    fun launch(context: Context, app: InstalledApp) {
        require(app.packageName.isNotBlank() && app.activity.isNotBlank()) { "App sin actividad de inicio." }
        context.startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(app.packageName, app.activity))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
