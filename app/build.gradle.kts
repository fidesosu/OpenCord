plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.parcelize)
}

/*
 * The official Discord Android app this client presents itself as. This is the only
 * thing that needs bumping over time: run scripts/discord-version.sh with a device that
 * has the latest official app (it reads both from it), or copy them from the official
 * app's Settings -> (bottom of the page), e.g. "355.10 (355010)".
 */
val discordVersionName = "355.10"
val discordVersionCode = 355010

android {
    namespace = "tools.senko.opencord"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "tools.senko.opencord"
        minSdk = libs.versions.minSdk.get().toInt()
        //noinspection OldTargetApi
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 2
        versionName = "0.1.0" // 1.0.0 = daily-drivable, on par with the official app

        buildConfigField("int", "DISCORD_VERSION_CODE", "$discordVersionCode")
        buildConfigField("String", "DISCORD_VERSION_NAME", "\"$discordVersionName - rn\"")
        buildConfigField("String", "URL_BASE", "\"https://discord.com\"")
        buildConfigField("String", "URL_API", "\"https://discord.com/api/v9\"")
        buildConfigField("String", "URL_CDN", "\"https://cdn.discordapp.com\"")
        buildConfigField("String", "CAPTCHA_KEY", "\"f5561ba9-8f1e-40ca-9b5b-a0b3f719ef34\"")
        buildConfigField(
            "String",
            "URL_GATEWAY",
            "\"wss://gateway.discord.gg/?encoding=json&v=9&compress=zlib-stream\"",
        )
    }

    // The translations, as resource qualifiers (fi-rFI): from the values-* folders, without
    // other qualifiers like values-night-v31
    val translations = project.projectDir.resolve("src/main/res")
        .listFiles { f -> f.isDirectory }
        ?.mapNotNull { it.name.split("values-").getOrNull(1) }
        ?.filter { Regex("""[a-z]{2,3}(-r[A-Z]{2})?""").matches(it) }
        ?.sorted()
        ?: error("could not get res values folders")

    androidResources {
        // Limit 3rd party strings to just the languages we support
        localeFilters += translations
        // The languages offered in the system's per-app language setting
        generateLocaleConfig = true
    }

    defaultConfig {
        // The in-app language picker's choices, as language tags (fi-FI)
        buildConfigField(
            "String[]",
            "APP_LOCALES",
            translations.joinToString(prefix = "{", postfix = "}") { buildString { append('"'); append(it.replace("-r", "-")); append('"') } },
        )
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("opencord-release.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "materialdrain"
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            // Signed like release when the keystore is set up, so debug and release builds install
            // over each other without losing the app's data (falls back to the debug key, e.g. on CI)
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile?.exists() == true && System.getenv("KEYSTORE_PASSWORD") != null) {
                signingConfig = releaseSigning
            }
        }
    }

    compileOptions {
        // java.time.* and friends on older Android versions
        isCoreLibraryDesugaringEnabled = true

        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            // Debug metadata
            excludes += "/**/*.version"
            excludes += "/kotlin-tooling-metadata.json"
            // Kotlin debugging (https://github.com/Kotlin/kotlinx.coroutines/issues/2274)
            excludes += "/DebugProbesKt.bin"
            // Reflection symbol list (https://stackoverflow.com/a/41073782/13964629)
            excludes += "/**/*.kotlin_builtins"
        }
    }

    lint {
        disable += "MissingTranslation"
        disable += "ExtraTranslation"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        optIn.addAll(
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.animation.ExperimentalAnimationApi",
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "kotlin.time.ExperimentalTime",
        )
    }
}

dependencies {
    implementation(project(":simpleast-compose"))

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.androidx.core)
    implementation(libs.bundles.androidx.compose)
    implementation(libs.bundles.androidx.room)
    implementation(libs.bundles.androidx.paging)
    implementation(libs.bundles.androidx.media3)
    implementation(libs.bundles.coil)
    implementation(libs.bundles.materii)
    implementation(libs.bundles.kotlinx)
    implementation(libs.bundles.ktor)
    implementation(libs.koin.compose)
    // The periodic notification check (Settings > Notifications)
    implementation(libs.androidx.work.runtime)
    implementation(libs.navreimagined)
    implementation(libs.hcaptcha)
    implementation(libs.shimmer)
    implementation(libs.androidx.emoji2.emojipicker)
    implementation(libs.accompanist.webview)

    ksp(libs.materii.partial.ksp)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
}
