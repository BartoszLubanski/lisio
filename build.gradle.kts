import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.npm.WasmNpmExtension

plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.detekt)
}

// Style and static analysis of all Kotlin code (#138): `./gradlew detekt`, `./gradlew detekt --auto-correct` repairs the formatting.
detekt {
    source.setFrom(
        fileTree(rootDir) {
            include("composeApp/src/**/*.kt", "androidApp/src/**/*.kt", "core/*/src/**/*.kt", "**/*.gradle.kts")
            exclude("**/build/**")
        },
    )
    config.setFrom("config/detekt.yml")
    baseline = file("config/detekt-baseline.xml")
    buildUponDefaultConfig = true
    parallel = true
}

dependencies {
    detektPlugins(libs.detekt.ktlint)
}

// Ktor 3.6.3 asks for exactly ws 8.20.1, which has known vulnerabilities (#318). Remove this once Ktor brings a newer one,
// then run `./gradlew kotlinWasmUpgradePackageLock`.
plugins.withType<WasmNodeJsRootPlugin> {
    the<WasmNpmExtension>().override("ws", libs.versions.ws.get())
}
