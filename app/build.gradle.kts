plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Easy version management:
// Edit rook.versionName and rook.versionCode in gradle.properties,
// or pass -PversionName=x.y.z -PversionCode=n on the command line.
val appVersionName = providers.gradleProperty("versionName")
    .orElse(providers.gradleProperty("rook.versionName"))
    .getOrElse("1.1.0")
val appVersionCode = providers.gradleProperty("versionCode")
    .orElse(providers.gradleProperty("rook.versionCode"))
    .map { it.toInt() }
    .getOrElse(2)

val releaseSigningValues = mapOf(
    "SIGNING_KEYSTORE_PATH" to providers.environmentVariable("SIGNING_KEYSTORE_PATH").orNull,
    "SIGNING_STORE_PASSWORD" to providers.environmentVariable("SIGNING_STORE_PASSWORD").orNull,
    "SIGNING_KEY_ALIAS" to providers.environmentVariable("SIGNING_KEY_ALIAS").orNull,
    "SIGNING_KEY_PASSWORD" to providers.environmentVariable("SIGNING_KEY_PASSWORD").orNull
)
val releaseSigningConfigured = releaseSigningValues.values.any { !it.isNullOrBlank() }
if (releaseSigningConfigured) {
    val missingSigningValues = releaseSigningValues
        .filterValues { it.isNullOrBlank() }
        .keys
    if (missingSigningValues.isNotEmpty()) {
        throw GradleException(
            "Release signing is partially configured; missing: ${missingSigningValues.joinToString()}"
        )
    }

    val keystore = file(requireNotNull(releaseSigningValues["SIGNING_KEYSTORE_PATH"]))
    if (!keystore.isFile) {
        throw GradleException("The configured release keystore file does not exist.")
    }
}

android {
    namespace = "com.rootlocalghost.rook"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.rootlocalghost.rook"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = file(requireNotNull(releaseSigningValues["SIGNING_KEYSTORE_PATH"]))
                storePassword = requireNotNull(releaseSigningValues["SIGNING_STORE_PASSWORD"])
                keyAlias = requireNotNull(releaseSigningValues["SIGNING_KEY_ALIAS"])
                keyPassword = requireNotNull(releaseSigningValues["SIGNING_KEY_PASSWORD"])
            }
        }
    }

    buildTypes {
        release {
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // Required so prebuilt UCI engine binaries packaged as
            // libstockfish.so / librubichess.so / liblc0.so are extracted to
            // applicationInfo.nativeLibraryDir and directly executable via ProcessBuilder.
            useLegacyPackaging = true
            // Stockfish is already stripped; preserve its verified 16 KB PT_LOAD alignment.
            keepDebugSymbols += "**/libstockfish.so"
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("Rook-v${output.versionName.get()}-universal.apk")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.chesslib)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
