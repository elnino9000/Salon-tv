plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.salon.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.salon.tv"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0"
    }

    // Sabit imza: güncellemeler eski sürümün üzerine kurulabilsin diye
    // anahtar depoda duruyor. Kişisel, hobi amaçlı bir proje için yeterli.
    signingConfigs {
        create("salon") {
            storeFile = file("salon.keystore")
            storePassword = "salontv"
            keyAlias = "salon"
            keyPassword = "salontv"
        }
    }

    buildTypes {
        release {
            // R8: kod küçültme ve optimizasyon
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("salon")
        }
        debug {
            signingConfig = signingConfigs.getByName("salon")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil:2.7.0") // fotoğraf indirme, önbellek
    implementation("com.squareup.okhttp3:okhttp:4.12.0") // görsel isteklerine kimlik eklemek için
}
