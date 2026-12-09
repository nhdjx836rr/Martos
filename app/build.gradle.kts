plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.martos"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.martos"
        minSdk = 31
        targetSdk = 35
        // En GitHub Actions cada compilación lleva su número, para saber qué versión está instalada.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        val sha = System.getenv("GITHUB_SHA")?.take(7) ?: "local"
        versionCode = run
        versionName = "0.1.$run ($sha)"
    }
    // Clave de depuración fija (pública a propósito: solo firma APKs de prueba). Sin ella, cada
    // compilación de GitHub saldría firmada distinto y no se podría actualizar encima.
    signingConfigs {
        getByName("debug") {
            storeFile = file("martos-debug.keystore")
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
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.savedstate)
    implementation(libs.androidx.datastore)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.tooling.preview)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
