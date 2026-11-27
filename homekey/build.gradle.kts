plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Salon'un HOME tuşu eklentisi. Erişilebilirlik hizmeti içerdiği için Google Play Protect
// internetten (Downloader vb.) kurulmasını engelliyor; bu yüzden ayrı bir paket ve ADB ile kurulur.
android {
    namespace = "com.salon.tv.homekey"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.salon.tv.homekey"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0"
    }

    signingConfigs {
        create("salon") {
            storeFile = file("../app/salon.keystore")
            storePassword = "salontv"
            keyAlias = "salon"
            keyPassword = "salontv"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("salon")
        }
        debug { signingConfig = signingConfigs.getByName("salon") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
