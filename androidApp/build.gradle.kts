// :androidApp -- the Android host. AGP 9 compiles Kotlin itself, so no Kotlin Android plugin is applied.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.hazia.chatelaine"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.hazia.chatelaine"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.0.1"
    }

    kotlin {
        jvmToolchain(21)
    }

    // Robolectric UI tests need the merged manifest (the test activity from ui-test-manifest).
    testOptions.unitTests.isIncludeAndroidResources = true

    // No dependency list sealed with Google's key in the APK (R16); F-Droid asks the same.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

// R16: no Google Play services or Firebase reach the app, through any library.
val noGoogleServices by tasks.registering {
    val classpaths = listOf("debugRuntimeClasspath", "releaseRuntimeClasspath").map { configurations.named(it) }
    doLast {
        val found = classpaths.flatMap { c -> c.get().incoming.resolutionResult.allComponents.mapNotNull { it.moduleVersion } }
            .filter { it.group.startsWith("com.google.android.gms") || it.group.startsWith("com.google.firebase") }
            .distinct()
        check(found.isEmpty()) { "Google services in the app (R16): ${found.joinToString()}" }
    }
}
tasks.named("check") { dependsOn(noGoogleServices) }

dependencies {
    implementation(project(":data"))
    implementation(project(":ui"))
    implementation(libs.compose.foundation)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.exifinterface)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
