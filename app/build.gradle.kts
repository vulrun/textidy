import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing is read from environment variables so no secrets live in the repo.
// See docs/RELEASING.md.
val releaseKeystore: String? = System.getenv("TEXTIDY_KEYSTORE")

android {
    namespace = "com.textidy.app"
    // Compose 1.13 needs compileSdk 37.1 or later.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.textidy.app"
        minSdk = 26
        targetSdk = 35
        // The release workflow sets these from the git tag (v1.2.3 -> 1.2.3 / 10203). See docs/RELEASING.md.
        versionCode = System.getenv("TEXTIDY_VERSION_CODE")?.toIntOrNull() ?: 100
        versionName = System.getenv("TEXTIDY_VERSION_NAME") ?: "0.1.0"

        // Settings > About links to the source code. GitHub Actions provides the repository;
        // local builds can set TEXTIDY_SOURCE_URL. When neither is set the link is hidden.
        val sourceUrl = System.getenv("TEXTIDY_SOURCE_URL")
            ?: System.getenv("GITHUB_REPOSITORY")?.let { repo ->
                "${System.getenv("GITHUB_SERVER_URL") ?: "https://github.com"}/$repo"
            }
        resValue("string", "source_url", sourceUrl.orEmpty())
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("TEXTIDY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TEXTIDY_KEY_ALIAS")
                keyPassword = System.getenv("TEXTIDY_KEY_PASSWORD")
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
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // AGP 9 turns resValues off by default; defaultConfig.resValue("source_url") needs it.
        resValues = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
