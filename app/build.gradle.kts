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
        versionCode = 2
        versionName = "1.1"
    }

    // Cheie fixă (în repo-ul privat), ca fiecare versiune nouă să se instaleze peste cea veche.
    signingConfigs {
        create("exelis") {
            storeFile = rootProject.file("signing/exelis-auto.jks")
            storePassword = "exelisauto"
            keyAlias = "exelis"
            keyPassword = "exelisauto"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("exelis")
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
