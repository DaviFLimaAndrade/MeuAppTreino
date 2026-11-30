plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.davi.meutreino"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.davi.meutreino"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // Chave fixa (no repositório) para que cada APK novo atualize o app sem conflito.
    // App pessoal: a chave não protege nada sensível.
    signingConfigs {
        getByName("debug") {
            storeFile = file("meutreino.keystore")
            storePassword = "meutreino123"
            keyAlias = "meutreino"
            keyPassword = "meutreino123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Assina o release com a chave de debug para dar pra instalar direto no celular
            signingConfig = signingConfigs.getByName("debug")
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
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
