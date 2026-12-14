plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ze.bloqueador"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ze.bloqueador"
        minSdk = 29          // Android 10+ (papel de "filtro de chamadas")
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    // Chave de "debug" fixa (versionada) para que cada APK gerado pelo GitHub
    // instale por cima do anterior sem precisar desinstalar.
    // Para a Play Store, use uma chave de release secreta (nunca no repositório).
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { t ->
            // ./gradlew testDebugUnitTest -Pscreenshots  -> gera docs/screenshots/*.png
            if (project.hasProperty("screenshots"))
                t.systemProperty("screenshots.dir", rootProject.file("docs/screenshots").absolutePath)
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
