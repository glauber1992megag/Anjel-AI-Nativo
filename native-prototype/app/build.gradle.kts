// Build do app Anjel-AI (protótipo nativo, Kotlin, minSdk 26, targetSdk 34).
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.anjel.ai"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.anjel.ai"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    // Armazenamento criptografado da chave da Gemini.
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    // Corrotinas para chamadas de rede sem travar a tela.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
