package com.leftovers.app.util

import android.content.Context
import java.io.File

/**
 * Downloads a new version and hands it to Android's installer, inside the app. Only the builds from GitHub have it
 * (the Dev build and the "-ai" APK, built with -PonDeviceAi, from src/github): F-Droid's build, and the plain APK it
 * is checked against, don't, as F-Droid updates the app itself. Without it, Download opens the release page.
 */
interface Installer {
    /** Downloads [url] into the app's own storage, reporting how far it's got from 0 to 1; the APK, checked to be Leftovers. */
    suspend fun download(context: Context, url: String, progress: (Float) -> Unit): File

    /**
     * Hands [apk] to Android, which asks the user to confirm the update. False when Leftovers first has to be allowed
     * to install apps: Android's page for that opens instead. [onFailed] gets a line to show if Android won't install it.
     */
    fun install(context: Context, apk: File, onFailed: (String) -> Unit): Boolean
}

object SelfUpdate {
    /** The installer, in the builds that have one; null in F-Droid's. */
    val installer: Installer? by lazy {
        runCatching { Class.forName("com.leftovers.app.util.GithubInstaller").getDeclaredConstructor().newInstance() as Installer }.getOrNull()
    }
}
