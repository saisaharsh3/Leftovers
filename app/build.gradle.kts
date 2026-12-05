import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

/**
 * Release signing comes from `keystore.properties` (local builds) or environment variables (CI).
 * Neither is committed; without them the release build is simply left unsigned.
 */
val signing = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(key: String, env: String): String? = signing.getProperty(key) ?: System.getenv(env)

/**
 * On-device AI (Gemini Nano, which Android keeps on phones like the Pixel 9 and OnePlus 15R), for the Dev build and
 * the GitHub release's "-ai" APK. Google's library for it isn't open source, so it's named on the build command
 * (-PonDeviceAi=group:name:version) and never in this file: F-Droid's build, and the plain APK it is checked against,
 * don't have it, and its code in src/ondevice isn't compiled without it.
 */
val onDeviceAi: String? = providers.gradleProperty("onDeviceAi").orNull

/** Fixed for every Dev build; see androidComponents below. */
val DEV_VERSION_CODE = 21

android {
    namespace = "com.leftovers.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.leftovers.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 37
        versionName = "1.11.0-rc11"
    }

    signingConfigs {
        val storePath = signingValue("storeFile", "SIGNING_STORE_FILE")
        if (storePath != null) {
            create("release") {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // Test builds install next to the real app (as "Leftovers Dev") instead of replacing it.
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            // Signed with the release key when it's available (local builds, and CI builds of dev), so each
            // new Leftovers Dev installs over the last one instead of failing with "App not installed".
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // Money owed links it sends open it, not the real app (see SharedOwed and the manifest).
            manifestPlaceholders["linkPage"] = "/Leftovers/add-dev"
            manifestPlaceholders["linkScheme"] = "leftovers-dev"
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            manifestPlaceholders["linkPage"] = "/Leftovers/add"
            manifestPlaceholders["linkScheme"] = "leftovers"
            // No git commit stamp in the APK, so builds of the same code always match byte for byte.
            vcsInfo.include = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Only for the "-ai" APK, built with -PonDeviceAi: the plain one and F-Droid's are as before.
            if (onDeviceAi != null) proguardFile("proguard-ondevice.pro")
        }
        // The Dev build testers install from GitHub: optimized like a release, so its speed is the real app's
        // (a debug build starts about three times slower and stutters), but it installs as Leftovers Dev.
        create("dev") {
            initWith(getByName("release"))
            applicationIdSuffix = ".dev"
            manifestPlaceholders["linkPage"] = "/Leftovers/add-dev"
            manifestPlaceholders["linkScheme"] = "leftovers-dev"
            // Each Dev build is numbered (1.8.2-dev.57, from the CI run), so testers can tell them apart.
            versionNameSuffix = "-dev" + (providers.gradleProperty("devNumber").orNull?.let { ".$it" } ?: "")
            matchingFallbacks += listOf("release")
            // Google's on-device AI library needs its parts kept whole (see proguard-ondevice.pro).
            if (onDeviceAi != null) proguardFile("proguard-ondevice.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Leave out the encrypted dependency list Google Play reads. F-Droid rejects it, and it keeps
    // the APK identical whoever builds it (so F-Droid can ship our signed release).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            // The Jakarta Mail jars each carry the same licence files (credited in THIRD_PARTY_NOTICES.md).
            // Their META-INF/javamail.* provider lists are kept: the library needs them at run time.
            excludes += setOf("META-INF/NOTICE.md", "META-INF/LICENSE.md", "META-INF/NOTICE", "META-INF/LICENSE")
            // PDF statements only need their text read: BouncyCastle's post-quantum tables (megabytes, never used to
            // open a PDF) are left out.
            excludes += setOf("org/bouncycastle/pqc/**", "org/bouncycastle/x509/**/*.properties")
        }
    }
    androidResources {
        // The PDF library's font for drawing pages, and its Chinese, Japanese and Korean character maps, aren't needed
        // to read a bank statement's text. Identity mappings stay, for PDFs whose fonts use them.
        ignoreAssetsPatterns += listOf("!LiberationSans-*.ttf", "!Uni*", "!Adobe-*", "!GB*", "!B5*", "!ETen*", "!HKscs*", "!KSC*", "!83pv*", "!90*", "!Add-*", "!CNS*", "!EUC*", "!Ext-*", "!H", "!V", "!78*", "!NWP*", "!RKSJ*", "!Hankaku", "!Hiragana", "!Katakana", "!Roman", "!WP-Symbol")
    }

    // Database upgrade tests run on the JVM (Robolectric), which reads the debug build's assets;
    // the schemas go there so release builds stay free of them.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    sourceSets {
        // The Dev build shares the debug build's name and amber icon.
        getByName("dev").res.srcDir("src/debug/res")
        getByName("debug").assets.srcDir("$projectDir/schemas")
        if (onDeviceAi != null) {
            getByName("dev").kotlin.directories += "src/ondevice/java"
            getByName("release").kotlin.directories += "src/ondevice/java"
            // The builds only on GitHub (Dev, and the "-ai" APK) download and install new versions themselves.
            // F-Droid's build, and the plain APK checked against it, never have it: F-Droid updates the app.
            getByName("dev").kotlin.directories += "src/github/java"
            getByName("release").kotlin.directories += "src/github/java"
            // Lets the AI settings see whether Android AICore is installed (the Dev build has its own copy).
            getByName("release").manifest.srcFile("src/ondevice/AndroidManifest.xml")
        }
    }
}

ksp {
    arg("room.generateKotlin", "true")
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Every Dev build has the same version code, so any of them installs over any other: testers can roll back to
// an older Dev build without uninstalling (Android refuses a lower version code). Releases are untouched.
androidComponents {
    onVariants(selector().withBuildType("dev")) { variant ->
        variant.outputs.forEach { it.versionCode.set(DEV_VERSION_CODE) }
    }
}

dependencies {
    testImplementation(libs.junit)
    // Real org.json for unit tests (the Android stub only throws on the JVM).
    testImplementation(libs.org.json)
    // A local HTTPS server for testing the WebDAV sync.
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.okhttp.tls)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    // A throwaway in-memory mail server for testing email detection.
    testImplementation(libs.greenmail)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.haze)
    implementation(libs.haze.blur)
    // Liquid glass (the picture behind bends at the edges) for the tab bar, on Android 13 and newer. Apache-2.0.
    implementation(libs.kyant.backdrop)
    implementation(libs.kyant.shapes)

    implementation(libs.androidx.glance.appwidget)
    // WebDAV for Sync between devices (Nextcloud, ownCloud...): needs PROPFIND, which HttpURLConnection can't send.
    implementation(libs.okhttp)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.exifinterface)
    // Email payment detection (IMAP over TLS). Only used when the user connects a mailbox.
    implementation(libs.angus.mail)
    implementation(libs.pdfbox.android)
    onDeviceAi?.let {
        add("devImplementation", it)
        add("releaseImplementation", it)
    }
}
