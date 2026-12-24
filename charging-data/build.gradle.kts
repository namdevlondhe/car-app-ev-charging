// The Overpass API client: plain JVM over OkHttp, tested against MockWebServer.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
    explicitApi()
}

sourceSets {
    // The recorded Overpass responses live with the parser's tests.
    test { resources.srcDirs("../charging-core/src/test/resources", "../data") }
}

dependencies {
    api(project(":charging-core"))
    api(libs.okhttp)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
