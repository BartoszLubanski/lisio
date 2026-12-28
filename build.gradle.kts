import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.npm.WasmNpmExtension

plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
}

// Ktor 3.6.3 asks for exactly ws 8.20.1, which has known vulnerabilities (#318). Remove this once Ktor brings a newer one,
// then run `./gradlew kotlinWasmUpgradePackageLock`.
plugins.withType<WasmNodeJsRootPlugin> {
    the<WasmNpmExtension>().override("ws", libs.versions.ws.get())
}
