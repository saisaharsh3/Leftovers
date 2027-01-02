package com.leftovers.app

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.leftovers.app.data.ThemeMode
import com.leftovers.app.ui.LeftoversNavHost
import com.leftovers.app.ui.components.AuroraBackground
import com.leftovers.app.ui.components.LocalHazeState
import com.leftovers.app.ui.screens.LockScreen
import com.leftovers.app.ui.screens.WelcomeScreen
import com.leftovers.app.ui.theme.LeftoversTheme
import com.leftovers.app.ui.theme.LocalAppColors
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.Money
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** FragmentActivity because the biometric prompt needs it. */
class MainActivity : FragmentActivity() {
    companion object {
        const val EXTRA_OPEN_ADD = "open_add"
        private const val OWN_SCREEN_GRACE_MS = 10 * 60_000L
        private const val SYNC_AFTER_LAUNCH_MS = 1_200L
    }

    /** Set when the widget or reminder asks to jump straight to "add". */
    private var openAddRequest by mutableStateOf(false)
    /** A long-press shortcut on the app icon: add income, or the shopping list. */
    private var shortcutScreen by mutableStateOf<String?>(null)
    /** Money owed sent from a friend's Leftovers, in the link this was opened with; shown once the app is unlocked. */
    private var sharedOwed by mutableStateOf<com.leftovers.app.util.SharedOwed.Shared?>(null)
    /** Entries a friend shared from their Leftovers, in the link this was opened with. */
    private var sharedEntries by mutableStateOf<com.leftovers.app.util.SharedEntries.Shared?>(null)

    /** A bank message (or any text) shared into Leftovers from another app (#76). */
    private var sharedText by mutableStateOf<String?>(null)

    private fun readShared(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { sharedText = it.take(2000) }
            return
        }
        val data = intent.data?.takeIf { com.leftovers.app.util.SharedOwed.isLink(it.scheme, it.host, it.path) } ?: return
        val link = data.toString()
        com.leftovers.app.util.SharedOwed.parse(link)?.let { sharedOwed = it; return }
        com.leftovers.app.util.SharedEntries.parse(link)?.let { sharedEntries = it }
    }
    private var locked by mutableStateOf(true)
    private var lockChecked by mutableStateOf(false)
    private var backgroundedAt = 0L
    private var firstStart = true
    /** When the app itself last opened another screen (photo picker, camera, share sheet, settings). */
    private var openedOwnScreenAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        preferHighestRefreshRate()
        com.leftovers.app.ui.components.Sounds.init(this)
        val container = (application as LeftoversApp).container
        openAddRequest = intent.getBooleanExtra(EXTRA_OPEN_ADD, false)
        if (savedInstanceState == null) {
            readShared(intent)
            shortcutScreen = intent.getStringExtra(com.leftovers.app.util.AppShortcuts.EXTRA_SCREEN)
            com.leftovers.app.util.AppShortcuts.publish(applicationContext)
        }
        // The eye on Home as it was left, before the first frame, so hidden amounts never flash on screen.
        com.leftovers.app.util.PrivacyMode.load(this)
        lifecycleScope.launch {
            val first = container.settings.settings.first()
            // Privacy mode on at the start, when asked for (#73); not again on rotating or coming back.
            if (savedInstanceState == null && first.hideAmountsOnOpen) com.leftovers.app.util.PrivacyMode.set(true)
            locked = first.appLock
            lockChecked = true
        }
        // Left open for a long time: look for a newer version every hour, only while the app is on screen.
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) {
                    kotlinx.coroutines.delay(com.leftovers.app.util.UpdateCheck.WHILE_OPEN_MS)
                    runCatching { container.autoUpdateCheck() }
                }
            }
        }

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val scope = rememberCoroutineScope()
            val s = settings
            if (s != null && lockChecked) {
                val themeDark = when (s.themeMode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }

                // Screenshots blocked (on by default with app lock): none, nor screen recording, and a blank Recents
                // preview. With app lock on but screenshots allowed, Recents still shows a blank preview (Android 13+).
                LaunchedEffect(s.appLock, s.blockScreenshots, s.blockScreenshotsLocked) {
                    val block = if (s.appLock) s.blockScreenshotsLocked else s.blockScreenshots
                    if (block) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                    if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!s.appLock)
                }

                val money = remember(s.currencyCode, s.exactAmounts) { Money(s.currencyCode, s.exactAmounts) }
                androidx.compose.runtime.SideEffect {
                    com.leftovers.app.ui.components.Sounds.enabled = s.sounds
                    com.leftovers.app.ui.components.Sounds.level = s.soundLevel
                    com.leftovers.app.ui.components.Haptics.enabled = s.haptics
                    com.leftovers.app.ui.components.Haptics.level = s.hapticLevel
                }
                val hazeState = rememberHazeState()
                val showLock = s.appLock && locked
                val backdrop = com.leftovers.app.ui.theme.Backdrop.of(s.backdrop)
                // The background photo, loaded again when a new one is chosen.
                var photo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.leftovers.app.ui.theme.BackgroundPhoto.Loaded?>(null) }
                androidx.compose.runtime.LaunchedEffect(s.photoVersion, backdrop, s.photoBlur) {
                    photo = if (backdrop != com.leftovers.app.ui.theme.Backdrop.PHOTO) null
                    else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        com.leftovers.app.ui.theme.BackgroundPhoto.loadWithFrost(this@MainActivity, s.photoBlur)
                    }
                }
                val dark = themeDark
                // Over a photo, only the text changes: white or black, picked by how bright the photo is unless chosen.
                val blackText = photo?.let { p ->
                    when (s.photoText) {
                        "WHITE" -> false
                        "BLACK" -> true
                        else -> p.bright
                    }
                }
                // Keep status/navigation bar icons readable: they follow the text over a photo, else the theme.
                val lightBars = blackText ?: !dark
                LaunchedEffect(lightBars) {
                    val style = if (!lightBars) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                LeftoversTheme(
                    darkTheme = dark, dynamicColor = s.dynamicColor, glassEffects = s.glassEffects || photo != null, pureBlack = s.pureBlack,
                    backdrop = backdrop, photo = photo?.photo, frost = photo?.frost, blackText = blackText == true, photoDim = s.photoDim,
                    accent = s.accentColor.takeIf { it != 0L }?.let { androidx.compose.ui.graphics.Color(it) },
                ) {
                    // Cards are liquid glass over a photo where the phone can draw it (Android 13+), with glass on.
                    val bgBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
                    val liquidCards = photo != null && android.os.Build.VERSION.SDK_INT >= 33 && s.liquidGlass
                    // Small, Medium or Large (Settings → Appearance): the whole app drawn smaller or bigger. On a
                    // narrow screen it's also fitted to the width, and the phone's font size is capped, so text never
                    // outgrows the boxes it sits in (#90).
                    val phoneDensity = androidx.compose.ui.platform.LocalDensity.current
                    val phoneWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
                    val sized = com.leftovers.app.ui.fittedDensity(phoneDensity.density, phoneDensity.fontScale, phoneWidth, s.appSize.scale)
                    CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides sized,
                        com.leftovers.app.ui.components.LocalBackgroundBackdrop provides (if (liquidCards) bgBackdrop else null),
                        com.leftovers.app.ui.screens.LocalEnvelopeTag provides s.plan.envelopeTag,
                        LocalMoney provides money,
                        com.leftovers.app.util.LocalUse24Hour provides when (s.timeFormat) {
                            com.leftovers.app.data.TimeFormat.H12 -> false
                            com.leftovers.app.data.TimeFormat.H24 -> true
                            com.leftovers.app.data.TimeFormat.PHONE -> android.text.format.DateFormat.is24HourFormat(this@MainActivity)
                        },
                        LocalHazeState provides hazeState,
                        LocalContentColor provides LocalAppColors.current.textPrimary,
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            // The aurora is a blur source so frosted bars pick up its colour.
                            AuroraBackground(Modifier.hazeSource(hazeState, zIndex = 0f).then(if (liquidCards) Modifier.layerBackdrop(bgBackdrop) else Modifier))
                            when {
                                !s.onboarded -> WelcomeScreen(defaultCurrency = s.currencyCode) { code ->
                                    scope.launch { container.settings.completeOnboarding(code) }
                                }
                                // The app keeps running under the lock, so unlocking goes back to the very screen it was
                                // on (an entry half typed included); while locked it's hidden from screen readers too.
                                else -> Box(if (showLock) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()) { LeftoversNavHost(
                                    openAdd = openAddRequest,
                                    onOpenAddHandled = { openAddRequest = false },
                                    shortcutScreen = shortcutScreen,
                                    onShortcutHandled = { shortcutScreen = null },
                                    sharedOwed = sharedOwed,
                                    onSharedHandled = { sharedOwed = null },
                                    sharedEntries = sharedEntries,
                                    onSharedEntriesHandled = { sharedEntries = null },
                                    sharedText = sharedText,
                                    onSharedTextHandled = { sharedText = null },
                                ) }
                            }
                            // After a crash: offer to report it. Nothing leaves the phone unless the user sends it.
                            var crash by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(com.leftovers.app.util.CrashReports.pending(this@MainActivity)) }
                            crash?.let { report ->
                                val done = { com.leftovers.app.util.CrashReports.clear(this@MainActivity); crash = null }
                                com.leftovers.app.ui.screens.GlassAlertDialog(
                                    onDismissRequest = done,
                                    title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.crash_title)) },
                                    text = {
                                        androidx.compose.material3.Text(
                                            androidx.compose.ui.res.stringResource(R.string.crash_body),
                                        )
                                    },
                                    confirmButton = {
                                        androidx.compose.material3.TextButton(onClick = { com.leftovers.app.util.CrashReports.openIssue(this@MainActivity, report); done() }) {
                                            androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.crash_report_github))
                                        }
                                    },
                                    dismissButton = {
                                        androidx.compose.foundation.layout.Row {
                                            androidx.compose.material3.TextButton(onClick = { com.leftovers.app.util.CrashReports.email(this@MainActivity, report); done() }) {
                                                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.crash_email))
                                            }
                                            androidx.compose.material3.TextButton(onClick = done) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.common_not_now)) }
                                        }
                                    },
                                )
                            }
                            // Under the lock screen: a solid cover, there at once (no fade), so nothing of the app shows
                            // through, and every touch stops at it.
                            if (showLock) {
                                Box(
                                    Modifier.fillMaxSize().background(LocalAppColors.current.background).pointerInput(Unit) {
                                        awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
                                    },
                                )
                            }
                            AnimatedVisibility(showLock, enter = fadeIn(), exit = fadeOut()) {
                                val kind by container.passcode.kind.collectAsStateWithLifecycle()
                                val code = kind
                                LockScreen(
                                    kind = code,
                                    onPhoneUnlock = ::authenticate,
                                    onFingerprint = if (code != null && s.lockFingerprint && biometricAvailable()) {
                                        { authenticateBiometric(code) }
                                    } else {
                                        null
                                    },
                                    check = { typed -> container.passcode.check(typed).also { if (it) locked = false } },
                                    waitMs = container.passcode::waitMs,
                                    canUsePhoneLock = phoneLockAvailable(),
                                )
                            }
                        }
                    }
                }
                LaunchedEffect(showLock) {
                    if (showLock) {
                        val code = container.passcode.kind.value
                        when {
                            code == null -> authenticate()
                            s.lockFingerprint -> authenticateBiometric(code)
                        }
                    }
                }
            }
        }
    }

    /**
     * Esc on a keyboard (tablets, Chromebooks) counts as exactly one Back. Left to the system it went back twice,
     * removing Home as well and leaving an empty screen.
     */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == android.view.KeyEvent.ACTION_UP) onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD, false)) openAddRequest = true
        intent.getStringExtra(com.leftovers.app.util.AppShortcuts.EXTRA_SCREEN)?.let { shortcutScreen = it }
        readShared(intent)
    }

    override fun onStart() {
        super.onStart()
        val container = (application as LeftoversApp).container
        lifecycleScope.launch {
            // On a cold start, let the first screen load its data before logging due subscriptions, which
            // writes to the database and makes every screen reload once more.
            if (firstStart) delay(SYNC_AFTER_LAUNCH_MS)
            firstStart = false
            container.syncRecurring()
        }
        // Background email checks can be held back for hours to save battery; opening the app catches up.
        container.emailAccount.connection.value?.let { com.leftovers.app.util.EmailSync.checkSoon(this, it.lastCheckedAt) }
        if (backgroundedAt > 0) {
            // Back from the background: a newer version out since shows on the bell without pulling down Home.
            lifecycleScope.launch { runCatching { container.autoUpdateCheck() } }
            val away = SystemClock.elapsedRealtime() - backgroundedAt
            // Picking a photo or sharing a file leaves the app on purpose; that doesn't lock it, unless it's long.
            val ownTrip = openedOwnScreenAt > 0 && away < OWN_SCREEN_GRACE_MS
            openedOwnScreenAt = 0
            if (!ownTrip) {
                lifecycleScope.launch {
                    val s = container.settings.settings.first()
                    if (s.appLock && away >= s.lockAfterSeconds * 1000L) locked = true
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    /** Ask for the fastest mode at the current resolution (90/120 Hz on phones that have it). */
    private fun preferHighestRefreshRate() {
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return
        val current = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    // Every screen the app opens goes through here, including startActivity and the photo and file pickers.
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: android.content.Intent, requestCode: Int, options: Bundle?) {
        openedOwnScreenAt = SystemClock.elapsedRealtime()
        super.startActivityForResult(intent, requestCode, options)
    }

    private fun biometricAvailable(): Boolean =
        BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    /** With an app PIN or password: fingerprint or face as a shortcut, with the code as the way back. */
    private fun authenticateBiometric(kind: com.leftovers.app.util.AppPasscode.Kind) {
        if (!biometricAvailable()) return
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    locked = false
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Leftovers")
            .setSubtitle("Use your fingerprint or face")
            .setNegativeButtonText(if (kind == com.leftovers.app.util.AppPasscode.Kind.PIN) "Use PIN" else "Use password")
            .setAllowedAuthenticators(BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(info)
    }

    private fun authenticate() {
        val manager = BiometricManager.from(this)
        val authenticators = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        val usable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            manager.canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS ||
                getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure
        }
        // Without any screen lock there's nothing to verify against, so don't trap the user.
        if (!usable) {
            locked = false
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    locked = false
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Leftovers")
            .setSubtitle("Use your fingerprint, face or screen lock")
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setAllowedAuthenticators(authenticators)
                } else {
                    @Suppress("DEPRECATION")
                    setDeviceCredentialAllowed(true)
                }
            }
            .build()
        prompt.authenticate(info)
    }

    /** Whether the phone has a screen lock (or fingerprint) that can unlock the app. */
    private fun phoneLockAvailable(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
    } else {
        getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure
    }
}
