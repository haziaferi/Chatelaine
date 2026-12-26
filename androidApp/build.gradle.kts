import com.android.build.api.artifact.SingleArtifact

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

    // The baseline holds what is known and waits (the app has no icon of its own yet); anything new fails the build.
    // The shared modules are read too, because each applies the lint plugin.
    lint {
        baseline = file("lint-baseline.xml")
        checkDependencies = true
        warningsAsErrors = true
        // They look at what was released lately, so they would fail a build in which nothing changed.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
        // Matters of style: "String.toUri" for "Uri.parse", and how Compose's own library names its functions.
        disable += setOf("UseKtx", "ModifierParameter", "ComposableNaming", "ModifierFactoryExtensionFunction")
        // The system's own ExifInterface had faults that were gone long before Android 13, the oldest this app runs on.
        disable += "ExifInterface"
    }

    // No dependency list sealed with Google's key in the APK (R16); F-Droid asks the same.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

// BackupRulesTest reads this file: a change to it alone runs the tests again.
tasks.withType<Test>().configureEach {
    inputs.file("build.gradle.kts").withPathSensitivity(PathSensitivity.RELATIVE)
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

// R15: the app needs no network, so its release build asks for none. A library could add the permission unnoticed.
val noInternetPermission by tasks.registering
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
    noInternetPermission {
        inputs.file(manifest)
        doLast {
            check("android.permission.INTERNET" !in manifest.get().asFile.readText()) {
                "The release build asks for the INTERNET permission (R15): ${manifest.get().asFile}"
            }
        }
    }
}
tasks.named("check") { dependsOn(noGoogleServices, noInternetPermission) }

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
