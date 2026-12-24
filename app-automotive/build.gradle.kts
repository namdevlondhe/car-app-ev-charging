// The Android Automotive OS app: the shared car screens in CarAppActivity, drawn by the car's templates host.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "dev.namdev.charging.automotive"
    compileSdk = 35

    defaultConfig {
        // The same application ID as the phone app: Play ships each to its own form factor.
        applicationId = "dev.namdev.charging"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Installable on the emulator; a real release is signed with the developer's own key.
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
}

dependencies {
    implementation(project(":car-app"))
    implementation(libs.car.app.automotive)
    // CarAppActivity extends FragmentActivity, but app-automotive ships fragment as a runtime-only dependency;
    // on the compile classpath too (same version), so lint can see that it is an Activity.
    implementation(libs.androidx.fragment)
}
