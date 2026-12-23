import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing comes from keystore.properties (never committed) or, on CI, from
// environment variables filled from GitHub secrets. Without either, `-PsignWithDebugKey=true`
// signs the release build with the debug key so it can still be installed for testing.
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use(::load)
    System.getenv("SIGNING_STORE_FILE")?.takeIf { it.isNotBlank() }?.let {
        setProperty("storeFile", it)
        setProperty("storePassword", System.getenv("SIGNING_STORE_PASSWORD").orEmpty())
        setProperty("keyAlias", System.getenv("SIGNING_KEY_ALIAS").orEmpty())
        setProperty("keyPassword", System.getenv("SIGNING_KEY_PASSWORD").orEmpty())
    }
}
val hasReleaseKey = keystore.getProperty("storeFile") != null

android {
    // The id stays brand-neutral on purpose so the display name can change,
    // and an application id can never change once the app is published.
    namespace = "io.github.devsahinur.keyboard"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.devsahinur.keyboard"
        minSdk = 26
        targetSdk = 36
        versionCode = (findProperty("appVersionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("appVersionName") as String?) ?: "0.1.0"
        // Where this build is published: "github" (the app links to new releases there) or
        // "play" (Play Store updates it; the app offers rating instead). -Pdistribution=play
        val distribution = (findProperty("distribution") as String?) ?: "github"
        buildConfigField("String", "DISTRIBUTION", "\"$distribution\"")
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
                ?: if (findProperty("signWithDebugKey") == "true") signingConfigs.getByName("debug") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        localeFilters += listOf("en", "bn")
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core:bangla"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
}
