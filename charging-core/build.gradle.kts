// Pure Kotlin: the station model, the OpenStreetMap parser, opening hours, filters, ranking and the cache.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
    explicitApi()
}

sourceSets {
    // The recorded Oslo response is also the app's demo area (car-app assets).
    test { resources.srcDir("../data") }
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
