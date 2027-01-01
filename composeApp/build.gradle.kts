import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinBrowserBundler

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.kover)
}

kotlin {
    android {
        namespace = "pl.lisio.app.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        androidResources { enable = true } // the notification icon and the Compose resources
        withHostTest {}
    }

    jvm("desktop")

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    // Without webpack: the browser loads the compiled modules as they are, so the build needs no npm packages for bundling.
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser(bundler = KotlinBrowserBundler.NONE)
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.domain)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.ktor.client.okhttp)
            }
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

compose.desktop {
    application {
        mainClass = "pl.lisio.app.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "Lisio"
            packageVersion = "1.0.0"
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "pl.lisio.app.resources"
    generateResClass = always
}

// Test coverage (#138), measured on the desktop, where both the shared tests and those of the screens run.
// "domain" is the code without screens and platforms, here and in :core:domain: at least 90% of its lines have to be covered
// (96.8% in December 2026).
dependencies { kover(projects.core.domain) }
kover {
    currentProject {
        instrumentation { disabledForTestTasks.add("testAndroidHostTest") }
        createVariant("domain") { add("desktop") }
    }
    reports {
        filters.excludes { classes("pl.lisio.app.resources.*", "*ComposableSingletons*", "*${'$'}${'$'}serializer") }
        variant("domain") {
            filtersAppend { includes { packages(listOf("model", "logic", "data", "account", "sync").map { "pl.lisio.app.$it" }) } }
            verify { rule { minBound(90) } }
        }
    }
}

// test classes run side by side; drawing the screens takes most of the time
tasks.withType<Test>().configureEach {
    maxParallelForks = 2
    maxHeapSize = "1g" // at the end every process joins its coverage with that of the others; with the default 512 MB it got lost
    // Screens are tested with the Polish texts. -PuiLanguage=en draws them in English, to look at the pictures in build/screens.
    systemProperty("user.language", providers.gradleProperty("uiLanguage").getOrElse("pl"))
    // tests read the course, the texts and the pictures straight from the project: without this a change of the content alone skips them
    inputs
        .files(fileTree("src/commonMain/composeResources"), rootProject.fileTree("art") { include("*.tsv") })
        .withPropertyName("content")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    // new reference pictures, or a comparison that was off before, make the tests run again (ReferenceScreensTest)
    if (name == "desktopTest") {
        inputs.files(fileTree("src/desktopTest/references")).withPropertyName("references").withPathSensitivity(PathSensitivity.RELATIVE)
        inputs.property("comparesScreens", providers.environmentVariable("LISIO_REFERENCES").isPresent)
    }
}
