plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

import java.io.File

val releaseStoreFile =
    providers.gradleProperty("sonora.release.storeFile").orNull
        ?: System.getenv("SONORA_RELEASE_STORE_FILE")
val releaseStorePassword =
    providers.gradleProperty("sonora.release.storePassword").orNull
        ?: System.getenv("SONORA_RELEASE_STORE_PASSWORD")
val releaseKeyAlias =
    providers.gradleProperty("sonora.release.keyAlias").orNull
        ?: System.getenv("SONORA_RELEASE_KEY_ALIAS")
val releaseKeyPassword =
    providers.gradleProperty("sonora.release.keyPassword").orNull
        ?: System.getenv("SONORA_RELEASE_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { value -> value != null }
val releaseKeystoreFile = releaseStoreFile?.let { path -> File(path) }

android {
    namespace = "app.sonora.music"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.sonora.music"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

val missingReleaseSigningMessage =
    "Release builds require signing credentials. Set sonora.release.storeFile, " +
        "sonora.release.storePassword, sonora.release.keyAlias, and sonora.release.keyPassword " +
        "(or the matching SONORA_RELEASE_* environment variables)."

tasks.matching {
    it.name in setOf("preReleaseBuild", "packageRelease", "packageReleaseBundle", "signReleaseBundle")
}.configureEach {
    doFirst {
        if (!hasReleaseSigning) throw GradleException(missingReleaseSigningMessage)
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":designsystem"))
    implementation(project(":core:model"))
    implementation(project(":sources"))
    implementation(project(":account"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.coil.compose)
    implementation(libs.androidx.palette)
}

dependencies {
    testImplementation(libs.junit)
}
