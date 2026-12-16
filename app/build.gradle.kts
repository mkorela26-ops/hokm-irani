plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val apiBaseUrl = providers.gradleProperty("API_BASE_URL").orElse("https://hokm-irani-api.onrender.com").get()
val supabaseUrl = providers.gradleProperty("SUPABASE_URL").orElse("https://jtxackvcqrspnopzfpml.supabase.co").get()
val supabasePublishableKey = providers.gradleProperty("SUPABASE_PUBLISHABLE_KEY").orElse("sb_publishable_EtKOkQod-4-YxAGXFhKYrA_53Lfz_K0").get()

android {
    namespace = "ir.hokm.irani"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.hokm.irani"
        minSdk = 23
        targetSdk = 35
        versionCode = 5
        versionName = "0.3.0"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$supabasePublishableKey\"")
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("junit:junit:4.13.2")
}
