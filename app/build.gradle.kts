plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val apiBaseUrl = providers.gradleProperty("API_BASE_URL").orElse("https://hokm-irani-api.onrender.com").get()

android {
    namespace = "ir.hokm.irani"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.hokm.irani"
        minSdk = 23
        targetSdk = 35
        versionCode = 4
        versionName = "0.2.5"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
