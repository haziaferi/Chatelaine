plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)

    // Room generates an `actual object` for the database constructor.
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.hazia.chatelaine.data"
        compileSdk = libs.versions.compileSdk.get().toInt()
        minSdk = libs.versions.minSdk.get().toInt()
        withHostTest {}
        lint { lintConfig = file("lint.xml") }
    }

    jvm("desktop")

    applyDefaultHierarchyTemplate()

    sourceSets {
        val jvmCommon = create("jvmCommon") { dependsOn(commonMain.get()) }
        androidMain { dependsOn(jvmCommon) }
        getByName("desktopMain") { dependsOn(jvmCommon) }

        commonMain.dependencies {
            api(project(":core"))
            api(libs.androidx.room.runtime)
            api(libs.androidx.sqlite)
            api(libs.kotlinx.datetime)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.androidx.sqlite.framework)
        }
        getByName("desktopMain").dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

// One database, one schema file per version, committed: a migration needs the previous version's file.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// MigrationTest starts from the first version's file. Only that one: the build itself writes the latest.
tasks.withType<Test>().configureEach {
    inputs.file("schemas/com.hazia.chatelaine.data.ChatelaineDatabase/1.json").withPathSensitivity(PathSensitivity.RELATIVE)
}

// The schema file is written beside the tasks' own outputs, so a result taken from the build cache would leave it as it
// was, and CI's check that the schema is committed (build.yml) would compare the old file with itself.
tasks.matching { it.name == "kspKotlinDesktop" || it.name == "kspAndroidMain" }.configureEach {
    outputs.doNotCacheIf("it writes data/schemas, which is not one of its outputs") { true }
}

// Both targets write the same schema file; running them in parallel races on it.
tasks.matching { it.name == "kspKotlinDesktop" }.configureEach {
    mustRunAfter("kspAndroidMain")
}

// Lint reads what Room writes for the tests without saying so, and Gradle stops a build that runs both.
tasks.matching { it.name == "generateAndroidHostTestLintModel" || it.name == "lintAnalyzeAndroidHostTest" }.configureEach {
    mustRunAfter("kspAndroidHostTest")
}
