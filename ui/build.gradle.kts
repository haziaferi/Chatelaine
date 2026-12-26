// :ui -- what both apps draw: strings, navigation, and (from later tasks) theme, components and screens.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(21)

    android {
        namespace = "com.hazia.chatelaine.ui"
        compileSdk = libs.versions.compileSdk.get().toInt()
        minSdk = libs.versions.minSdk.get().toInt()
    }

    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            api(project(":data"))
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            // Navigator exposes StateFlow.
            api(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            // The phone's back (BackHandler).
            implementation(libs.androidx.activity.compose)
            // The phone's camera (camera.md): CameraX, no Google services (R16).
            implementation(libs.androidx.camera.core)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
        }
        getByName("desktopTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.compose.ui.test)
            implementation(compose.desktop.currentOs)
        }
    }
}

// Files outside the test sources that tests read: a change to one of them alone runs the tests again.
tasks.withType<Test>().configureEach {
    inputs.files(
        "../docs/design/sentences.md", "../design/stage2/tokens.css", "src/commonMain/kotlin/com/hazia/chatelaine/ui/i18n/Strings.kt",
    ).withPathSensitivity(PathSensitivity.RELATIVE)
}
