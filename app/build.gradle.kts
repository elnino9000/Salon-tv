plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Ekran görüntüsü testi: ./gradlew :app:recordPaparazziDebug
    id("app.cash.paparazzi")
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
            // R8: kod küçültme ve optimizasyon. Compose arayüzleri bunsuz belirgin şekilde yavaş çalışır.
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.zxing:core:3.5.3") // telefon paneli için QR kod
    implementation("io.coil-kt:coil-compose:2.7.0") // YouTube/Netflix görselleri
    implementation("com.squareup.okhttp3:okhttp:4.12.0") // görsel isteklerine kimlik eklemek için
    implementation("androidx.compose.material:material-icons-core") // ayarlar dişlisi vb.

    testImplementation("junit:junit:4.13.2")
}
