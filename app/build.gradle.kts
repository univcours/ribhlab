plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.rivocaption.editor"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.rivocaption.editor"
        minSdk = 26
        targetSdk = 36
        versionCode = 25
        versionName = "0.4.11"
    }
    // Owner-provided AdMob identifiers, verified from the supplied console screenshots.
    // DEBUG always uses Google test ad units, never live monetization.
    // HTTPS-only server URL, never a third-party API token in the mobile binary.
    val rawCloudEndpoint = System.getenv("RIVOCAPTION_CLOUD_ENDPOINT").orEmpty()
    val cloudEndpoint = rawCloudEndpoint.takeIf {
        it.startsWith("https://") && it.length <= 240 &&
            !it.contains('"') && !it.contains('\\')
    }.orEmpty()
    defaultConfig {
        buildConfigField("String", "CLOUD_ENDPOINT", "\"" + cloudEndpoint + "\"")
    }
    val adMobAppId = System.getenv("RIVOCAPTION_ADMOB_APP_ID")
        ?.takeIf { it.matches(Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")) }
        ?: "ca-app-pub-7945572016731367~3486566748"
    val adMobBannerId = System.getenv("RIVOCAPTION_ADMOB_BANNER_ID")
        ?.takeIf { it.matches(Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")) }
        ?: "ca-app-pub-7945572016731367/5530149847"
    val adMobInterstitialId = System.getenv("RIVOCAPTION_ADMOB_INTERSTITIAL_ID")
        ?.takeIf { it.matches(Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")) }
        ?: "ca-app-pub-7945572016731367/8052371400"
    val liveAdsReady = adMobAppId.startsWith("ca-app-pub-7945572016731367~") &&
        adMobBannerId.startsWith("ca-app-pub-7945572016731367/") &&
        adMobInterstitialId.startsWith("ca-app-pub-7945572016731367/")
    defaultConfig {
        manifestPlaceholders["admobAppId"] =
            adMobAppId ?: "ca-app-pub-3940256099942544~3347511713"
    }
    val keystoreFile = System.getenv("ANDROID_KEYSTORE_FILE")
    val keystorePass = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val keyAliasValue = System.getenv("ANDROID_KEY_ALIAS")
    val keyPass = System.getenv("ANDROID_KEY_PASSWORD")
    val signingReady = listOf(keystoreFile, keystorePass, keyAliasValue, keyPass).all { !it.isNullOrBlank() }
    if (signingReady) {
        signingConfigs {
            create("environmentRelease") {
                storeFile = file(keystoreFile!!)
                storePassword = keystorePass!!
                keyAlias = keyAliasValue!!
                keyPassword = keyPass!!
            }
        }
    }
    // Long-lived DEBUG-ONLY key. Known public debug credentials; NEVER use in release.
    signingConfigs {
        create("stableTestSigning") {
            storeFile = file("../.github/signing/rivocaption-ci-debug.jks")
            storePassword = "AndroidDebugOnly2026"
            keyAlias = "rivocaption-ci-debug"
            keyPassword = "AndroidDebugOnly2026"
        }
    }
    buildTypes {
        release {
            // LIVE production IDs, never Google's sample IDs.
            buildConfigField("String", "ADMOB_APP_ID", "\"$adMobAppId\"")
            buildConfigField("String", "ADMOB_BANNER_ID",
                if (liveAdsReady) "\"$adMobBannerId\"" else "\"\"")
            buildConfigField("boolean", "ADMOB_ENABLED", liveAdsReady.toString())
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$adMobInterstitialId\"")
            isMinifyEnabled = false
            if (signingReady) signingConfig = signingConfigs.getByName("environmentRelease")
        }
        debug {
            // TEST only: never generate genuine impressions while developing.
            buildConfigField("String", "ADMOB_APP_ID",
                "\"ca-app-pub-3940256099942544~3347511713\"")
            buildConfigField("String", "ADMOB_BANNER_ID",
                "\"ca-app-pub-3940256099942544/9214589741\"")
            buildConfigField("boolean", "ADMOB_ENABLED", "true")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID",
                "\"ca-app-pub-3940256099942544/1033173712\"")
            manifestPlaceholders["admobAppId"] =
                "ca-app-pub-3940256099942544~3347511713"
            signingConfig = signingConfigs.getByName("stableTestSigning")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-effect:1.11.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("com.google.mlkit:translate:17.0.3")
    // Official Google Play updates. Never sideload or self-install new APKs.
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.google.android.gms:play-services-ads:25.4.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("dev.ffmpegkit-maintained:whisper-android:1.0.0")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
