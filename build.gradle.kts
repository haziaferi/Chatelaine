// Declares every plugin once so the modules share one resolved version of each.
plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.jetbrains.compose) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Every module's tests: a hung test fails its task after 20 minutes instead of holding CI for hours, and each test's
// start, pass, skip or failure is logged, so the log names a test that hangs.
subprojects {
    tasks.withType<Test>().configureEach {
        timeout.set(java.time.Duration.ofMinutes(20))
        testLogging {
            events("started", "passed", "skipped", "failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
        // What the tests and their libraries put in the temporary folder goes in one of the task's own, emptied before
        // and after: Java deletes only an empty folder as it ends, and Windows no library file still in use. Its name is
        // short, "t/tAHT" for testAndroidHostTest: Robolectric names a folder after each test, and Windows opens no
        // database at 260 characters or more.
        val temp = layout.buildDirectory.dir("t/${name.first()}${name.filter(Char::isUpperCase)}").get().asFile
        jvmArgumentProviders.add(TemporaryFolder(temp))
        doFirst {
            temp.deleteRecursively()
            temp.mkdirs()
        }
        doLast { temp.deleteRecursively() }
    }
}

/** Not one of the task's inputs: where the folder is changes no result. */
class TemporaryFolder(@get:Internal val folder: File) : CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Djava.io.tmpdir=$folder")
}
