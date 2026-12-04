plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.lucaomemo.claudio"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lucaomemo.claudio"
        minSdk = 24
        targetSdk = 34
        // sobe sozinho a cada build, para o Android aceitar como atualizacao
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.2"
    }

    // Mesma chave em todo build: assim o APK novo instala POR CIMA do antigo.
    signingConfigs {
        create("claudio") {
            storeFile = file("claudio.keystore")
            storePassword = "claudio123"
            keyAlias = "claudio"
            keyPassword = "claudio123"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("claudio")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("claudio")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    androidResources {
        noCompress += "bin"
    }
}
