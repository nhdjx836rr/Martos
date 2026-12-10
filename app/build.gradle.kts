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
    // Firma privada de Martos: solo existe en los secretos de GitHub (MARTOS_KEYSTORE_B64 y MARTOS_KEY_PASSWORD),
    // nunca en el código. Así nadie más puede sacar un "Martos" que se instale encima del tuyo.
    // Sin ella (compilando en local) se usa la clave de depuración propia del ordenador.
    val keystore = System.getenv("MARTOS_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (keystore != null) create("martos") {
            storeFile = keystore
            storePassword = System.getenv("MARTOS_KEY_PASSWORD")
            keyAlias = "martos"
            keyPassword = System.getenv("MARTOS_KEY_PASSWORD")
        }
    }
    buildTypes {
        // La APK que se publica es "release": sin el modo depuración, Compose va muchísimo más fluido.
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        if (keystore != null) {
            getByName("debug") { signingConfig = signingConfigs.getByName("martos") }
            getByName("release") { signingConfig = signingConfigs.getByName("martos") }
        }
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
    // Instala los perfiles de arranque de Compose: menos tirones la primera vez que se abre cada pantalla.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
