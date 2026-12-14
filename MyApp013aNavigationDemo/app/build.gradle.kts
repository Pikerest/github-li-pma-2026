plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.myapp013anavigationdemo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.myapp013anavigationdemo"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation("androidx.navigation:navigation-fragment-ktx:2.10.2")
    implementation("androidx.navigation:navigation-ui-ktx:2.10.2")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
}
