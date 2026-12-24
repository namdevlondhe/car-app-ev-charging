// The car screens (Car App Library templates), shared by the Android Auto (app-mobile) and Android Automotive
// (app-automotive) apps.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "dev.namdev.charging.car"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    // The Oslo snapshot: the demo area, used without a network.
    sourceSets["main"].assets.srcDir(rootProject.file("data"))

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    api(project(":charging-data"))
    api(libs.car.app)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.car.app.testing)
    testImplementation(libs.kotlinx.coroutines.test)
}
