// :desktopApp -- the Windows host: one Compose Desktop window.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":data"))
    implementation(project(":ui"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "com.hazia.chatelaine.MainKt"
    }
}

// The stage 1 debug harness (src/harness/kotlin/.../Harness.kt), a source set of its own so it never ships in the
// Windows jar: `./gradlew :desktopApp:harness --args="--data build/harness-data list"`. It sees the app's classes
// (it takes the same single-instance lock) and the app's dependencies.
val harness: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}
configurations[harness.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[harness.runtimeOnlyConfigurationName].extendsFrom(configurations.runtimeOnly.get())

tasks.register<JavaExec>("harness") {
    group = "verification"
    description = "Runs the provisional stage 1 debug harness; pass the action with --args."
    classpath = harness.runtimeClasspath
    mainClass = "com.hazia.chatelaine.HarnessKt"
    workingDir = rootProject.projectDir
}

// The tests build the harness too, so a change that breaks it shows in the suite rather than at its next use.
tasks.test { dependsOn(harness.classesTaskName) }
