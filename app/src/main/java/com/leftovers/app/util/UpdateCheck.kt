package com.leftovers.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.leftovers.app.LeftoversApp
import com.leftovers.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Tells the user when a newer version is out, if they turn it on (Settings → Tell me about new versions).
 * It asks GitHub for the latest release when the app opens, every hour while it's open, and once a day in the
 * background: one small request with nothing about the user in it.
 * Off by default: F-Droid and Obtainium already update the app.
 */
object UpdateCheck {
    const val CHANNEL_ID = "updates"
    private const val WORK_NAME = "update_check"
    private const val LATEST = "https://api.github.com/repos/saisaharsh3/Leftovers/releases/latest"
    private const val DEV = "https://api.github.com/repos/saisaharsh3/Leftovers/releases/tags/dev-build"
    /** Every release, pre-releases too, newest first: for a pre-release installed, the next one is one as well. */
    private const val ALL = "https://api.github.com/repos/saisaharsh3/Leftovers/releases?per_page=15"

    /**
     * [publishedAt]: when it went up (epoch millis), for the Dev build, whose version doesn't change. [apk]: the file
     * to download for the app to install itself (the Dev build's, or the "-ai" APK), or empty.
     */
    data class Release(val version: String, val url: String, val publishedAt: Long = 0, val apk: String = "")

    /** F-Droid and the apps that install from its repository. */
    private val FDROID_CLIENTS = setOf("org.fdroid.fdroid", "org.fdroid.basic", "com.looker.droidify", "com.machiav3lli.fdroid", "in.sunilpaulmathew.izzyondroid")

    /**
     * Installed from F-Droid: its update comes a few days after GitHub's, once F-Droid has built it. The APK on GitHub
     * is the same app, signed the same (the build is reproducible), so it installs over this one.
     */
    fun fromFdroid(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val from = if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(context.packageName).installingPackageName
        else @Suppress("DEPRECATION") pm.getInstallerPackageName(context.packageName)
        from in FDROID_CLIENTS
    }.getOrDefault(false)

    /** Leftovers Dev follows the Dev build, not releases. */
    fun isDevBuild(context: Context) = context.packageName.endsWith(".dev")

    /** A release as one string, to keep the one found until it's installed. */
    fun encode(release: Release) = "${release.version}\n${release.url}\n${release.publishedAt}\n${release.apk}"

    fun decode(text: String?): Release? = text?.split('\n')?.takeIf { it.size in 3..4 }
        ?.let { Release(it[0], it[1], it[2].toLongOrNull() ?: 0, it.getOrElse(3) { "" }) }

    /** Whether [release] is newer than what's installed. */
    fun isNewerThanInstalled(context: Context, release: Release): Boolean {
        if (!isDevBuild(context)) return isNewer(release.version, installed(context))
        // A Dev build is installed after it's published, so one published after this install is newer.
        val updated = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(Long.MAX_VALUE)
        return release.publishedAt > updated
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "New versions", NotificationManager.IMPORTANCE_LOW).apply {
            description = "When a newer version of Leftovers is out"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun schedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        // With the app closed, even for weeks: Leftovers Dev every six hours, as a new build comes out most days; the
        // app once a day.
        val request = (if (isDevBuild(context)) PeriodicWorkRequestBuilder<UpdateCheckWorker>(6, TimeUnit.HOURS) else PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // UPDATE, so a phone that had the old weekly check moves to the new one.
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /**
     * Whether an automatic check (opening the app, coming back to it, the hourly one while it's open) is due: each
     * time, but not twice within [AUTO_GAP_MS], so opening and closing the app quickly never runs into GitHub's limit
     * of 60 an hour. Pulling down on Updates always checks.
     */
    fun autoCheckDue(context: Context): Boolean {
        val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("last_auto", 0L) < AUTO_GAP_MS) return false
        prefs.edit().putLong("last_auto", now).apply()
        return true
    }

    /** The newest version for this app: the Dev build for Leftovers Dev; for a pre-release, the newest of any kind. */
    suspend fun latest(context: Context): Result<Release> =
        latest(isDevBuild(context), '-' in installed(context)).onSuccess {
            context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().putLong("last_checked", System.currentTimeMillis()).apply()
        }

    /** When GitHub last answered a check, here or in the background; 0 if it never has. */
    fun lastChecked(context: Context): Long = context.getSharedPreferences("updates", Context.MODE_PRIVATE).getLong("last_checked", 0L)

    /** The latest release on GitHub; with [preRelease], the newest one, pre-releases too. */
    suspend fun latest(dev: Boolean = false, preRelease: Boolean = false): Result<Release> = withContext(Dispatchers.IO) {
        runCatching {
            val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
            val all = !dev && preRelease
            val request = Request.Builder().url(if (dev) DEV else if (all) ALL else LATEST).header("Accept", "application/vnd.github+json").build()
            client.newCall(request).execute().use { response ->
                // GitHub answers 60 checks an hour per network without an account; past that it says 403 or 429.
                if (response.code == 403 || response.code == 429) error("GitHub's limit for checks was reached. Try again in an hour.")
                if (!response.isSuccessful) error("GitHub didn't answer (${response.code}). Try again later.")
                val text = response.body?.string().orEmpty()
                // Versions only ("v1.11.0-rc7"), not the Dev builds kept as releases ("dev-…").
                val json = if (all) {
                    val list = org.json.JSONArray(text)
                    (0 until list.length()).map { list.getJSONObject(it) }
                        .firstOrNull { !it.optBoolean("draft") && it.optString("tag_name").startsWith("v") } ?: error("No releases on GitHub yet.")
                } else JSONObject(text)
                val published = runCatching { java.time.Instant.parse(json.getString("published_at")).toEpochMilli() }.getOrDefault(0L)
                // The Dev build's name says when it was built: "Dev build 29 Oct 14:35 UTC".
                val version = if (dev) json.optString("name", "Dev build") else json.getString("tag_name").removePrefix("v")
                // The file the app installs itself from: the Dev build's, or the release's "-ai" APK (the builds that can).
                val assets = json.optJSONArray("assets")
                val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
                    .firstOrNull { a -> a.optString("name").let { if (dev) it == "leftovers-dev.apk" else it.endsWith("-ai.apk") } }
                    ?.optString("browser_download_url").orEmpty()
                Release(version, json.optString("html_url", "https://github.com/saisaharsh3/Leftovers/releases/latest"), published, apk)
            }
        }
    }

    /** The version this app is, without "-dev" (a pre-release keeps its "-rc1", so the full release counts as newer). */
    fun installed(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty().substringBefore("-dev")

    /**
     * Whether [candidate] ("1.9.0") is newer than [current] ("1.8.1"). A full release is newer than its own
     * pre-release ("1.10.0" after "1.10.0-rc1"), and a pre-release isn't newer than the full release it leads to.
     */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.trim().substringBefore('-').split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        if (a.zip(b).all { (x, y) -> x == y } && a.size == b.size) {
            // Two pre-releases of the same version: the later one ("rc7" after "rc6").
            fun pre(v: String) = v.trim().substringAfter('-', "").filter(Char::isDigit).toIntOrNull()
            if ('-' in candidate.trim() && '-' in current.trim()) return (pre(candidate) ?: 0) > (pre(current) ?: 0)
            return '-' !in candidate.trim() && '-' in current.trim()
        }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** The shortest time between two automatic checks. */
    const val AUTO_GAP_MS = 10 * 60 * 1000L

    /** While the app stays open, how often it looks again. */
    const val WHILE_OPEN_MS = 60 * 60 * 1000L

    /** A new version still not installed this long after its notification is told about once more. */
    private const val REMIND_AFTER_MS = 3 * 24 * 60 * 60 * 1000L

    /**
     * Whether the banner that [found] is out should show, in the app while it's in use: once for each version, so it
     * doesn't come back every time the app opens.
     */
    fun bannerOnce(context: Context, found: String): Boolean {
        val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
        if (prefs.getString("banner_shown", null) == found) return false
        prefs.edit().putString("banner_shown", found).apply()
        return true
    }

    private const val NOTIFICATION_ID = 61

    /**
     * A notification that [release] is out, once for each version (or Dev build), alongside the bell's dot, and once
     * more if it still isn't installed three days later, for a phone the app hasn't been opened on. Tapping it opens
     * Updates, where it downloads and installs.
     */
    suspend fun notifyOnce(context: Context, settings: com.leftovers.app.data.SettingsRepository, release: Release, now: Long = System.currentTimeMillis()) {
        val key = "${release.version}@${release.publishedAt}"
        val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
        if (settings.settings.first().updateNotified == key) {
            if (prefs.getString("reminded", null) == key || now - prefs.getLong("notified_at", now) < REMIND_AFTER_MS) return
            notify(context, release, reminder = true)
            prefs.edit().putString("reminded", key).apply()
            return
        }
        notify(context, release)
        prefs.edit().putLong("notified_at", now).apply()
        settings.setUpdateNotified(key)
    }

    fun notify(context: Context, release: Release, reminder: Boolean = false) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 21,
            Intent(context, com.leftovers.app.MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(AppShortcuts.EXTRA_SCREEN, AppShortcuts.SCREEN_UPDATES),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val here = SelfUpdate.installer != null && release.apk.isNotEmpty()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(
                when {
                    reminder && release.version.startsWith("Dev") -> "A new Dev build is still waiting"
                    reminder -> "Leftovers ${release.version} is still waiting"
                    release.version.startsWith("Dev") -> "A new Leftovers ${release.version} is out"
                    else -> "Leftovers ${release.version} is out"
                },
            )
            .setContentText(
                when {
                    here -> "Tap to download and install it."
                    release.version.startsWith("Dev") -> "Tap to download it."
                    fromFdroid(context) -> "On GitHub now, in F-Droid in a few days. Tap to see what's new."
                    else -> "Tap to see what's new. F-Droid and Obtainium will offer it too."
                },
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    /** Updates was opened: the notification goes with the dot. */
    fun clearNotification(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
}

class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = (applicationContext as LeftoversApp).container.settings
        val s = settings.settings.first()
        if (!s.updateCheck && !UpdateCheck.isDevBuild(applicationContext)) return Result.success()
        val release = UpdateCheck.latest(applicationContext).getOrElse { return Result.retry() }
        // Kept for the bell's dot and Updates too; each version (or Dev build) is told about once.
        if (UpdateCheck.isNewerThanInstalled(applicationContext, release)) {
            settings.setUpdateAvailable(UpdateCheck.encode(release))
            UpdateCheck.notifyOnce(applicationContext, settings, release)
        }
        return Result.success()
    }
}
