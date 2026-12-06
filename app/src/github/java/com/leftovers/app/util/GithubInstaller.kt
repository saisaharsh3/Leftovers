package com.leftovers.app.util

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads a new version from GitHub and installs it through an Android install session (see [Installer]). Found by
 * name. The download is kept in the app's own files, not its cache: Android clears every app's cache to make room
 * for an install when the phone is nearly full, which took the file away mid-install.
 */
@Suppress("unused")
class GithubInstaller : Installer {
    override suspend fun download(context: Context, url: String, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "update").apply { mkdirs() }
        val part = File(dir, "leftovers-update.part")
        val apk = File(dir, "leftovers-update.apk")
        apk.delete()
        val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("GitHub didn't send it (${response.code}). Try again later.")
            val body = response.body ?: error("GitHub sent nothing. Try again later.")
            val total = body.contentLength().takeIf { it > 0 }
            body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        total?.let { progress((done.toFloat() / it).coerceIn(0f, 1f)) }
                    }
                }
            }
        }
        // Only ever Leftovers itself: anything else is thrown away. Android also checks it's signed the same as this one.
        val info = context.packageManager.getPackageArchiveInfo(part.path, 0)
        if (info?.packageName != context.packageName) {
            part.delete()
            error("That download wasn't Leftovers, so it was deleted.")
        }
        if (!part.renameTo(apk)) error("Couldn't keep the download. Try again.")
        apk
    }

    override fun install(context: Context, apk: File, onFailed: (String) -> Unit): Boolean {
        val pm = context.packageManager
        if (!pm.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val app = context.applicationContext
        val action = "${app.packageName}.UPDATE_INSTALLED"
        // Android reports back here: first to ask the user to confirm, then whether it worked.
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        @Suppress("DEPRECATION")
                        val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                        confirm?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        return
                    }
                    PackageInstaller.STATUS_SUCCESS -> {}
                    PackageInstaller.STATUS_FAILURE_ABORTED -> {}
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        onFailed("Android couldn't update over the Leftovers you have, as it was installed from somewhere else. Get this version where you got Leftovers.")
                    PackageInstaller.STATUS_FAILURE_STORAGE -> onFailed("There isn't enough space on the phone. Free some up and try again.")
                    else -> onFailed("Android couldn't install it. Try again, or download it from GitHub.")
                }
                runCatching { app.unregisterReceiver(this) }
                apk.delete()
            }
        }
        ContextCompat.registerReceiver(app, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        return runCatching {
            val installer = pm.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(app.packageName)
                setSize(apk.length())
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                apk.inputStream().use { input -> session.openWrite("leftovers.apk", 0, apk.length()).use { out -> input.copyTo(out); session.fsync(out) } }
                val status = PendingIntent.getBroadcast(
                    app, id, Intent(action).setPackage(app.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
                )
                session.commit(status.intentSender)
            }
            true
        }.getOrElse {
            runCatching { app.unregisterReceiver(receiver) }
            onFailed("Android couldn't start the install. Try again.")
            true
        }
    }
}
