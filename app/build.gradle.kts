import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ro.touareg.video"
    compileSdk = 35

    defaultConfig {
        applicationId = "ro.touareg.video"
        minSdk = 30
        targetSdk = 35
        versionCode = 16
        versionName = "1.14"
    }

    // Cheia de semnare NU e in repo (repo-ul e public).
    // Pe calculator: keystore/keystore.properties + keystore/exelis-auto-release.jks (folder ignorat de git).
    // Pe GitHub: secretele SIGNING_KEYSTORE_BASE64 si SIGNING_PASSWORD (vezi .github/workflows/build.yml).
    val signingProps = Properties().apply {
        val f = rootProject.file("keystore/keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    val signingStore = System.getenv("SIGNING_KEYSTORE") ?: signingProps.getProperty("storeFile")
    val signingPass = System.getenv("SIGNING_PASSWORD") ?: signingProps.getProperty("password")
    val hasSigningKey = !signingStore.isNullOrBlank() && !signingPass.isNullOrBlank() &&
        rootProject.file(signingStore).exists()

    signingConfigs {
        if (hasSigningKey) {
            create("exelis") {
                storeFile = rootProject.file(signingStore!!)
                storePassword = signingPass
                keyAlias = "exelis"
                keyPassword = signingPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Fara cheie (ex. pe alt calculator) se semneaza cu cheia de debug, doar pentru test.
            signingConfig = signingConfigs.getByName(if (hasSigningKey) "exelis" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        // Aplicație personală: nu oprim compilarea pentru avertismente Play Store.
        checkReleaseBuilds = false
        abortOnError = false
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
