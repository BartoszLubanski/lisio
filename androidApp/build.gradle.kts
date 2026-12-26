plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// The key of the store is never in the repository. Its data come from ~/.gradle/gradle.properties or, in CI, from
// ORG_GRADLE_PROJECT_* variables; without them the release build stays unsigned and everybody can still make it.
val signingData = listOf("lisio.keystore", "lisio.keystore.password", "lisio.key.alias", "lisio.key.password")
    .map { providers.gradleProperty(it).orNull }

// Every release needs a higher number than the one before. Releases are built from main, where every pull request is one commit.
val commitCount = providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }.standardOutput.asText.map { it.trim().toInt() }

// The Android app: launcher, theme and one activity. Everything else is shared code in :composeApp.
android {
    namespace = "pl.lisio.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "pl.lisio.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
    signingConfigs {
        if (signingData.all { it != null }) create("store") {
            storeFile = file(signingData[0]!!)
            storePassword = signingData[1]
            keyAlias = signingData[2]
            keyPassword = signingData[3]
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("store")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    variant.outputs.forEach { it.versionCode.set(commitCount) }
}

dependencies {
    implementation(projects.composeApp)
    implementation(libs.androidx.activity.compose)
}
