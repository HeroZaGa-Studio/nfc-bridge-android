plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

val nfcVersionCode = rootProject.extra["nfcToolsVersionCode"] as Int
val nfcVersionName = rootProject.extra["nfcToolsVersionName"] as String
val nfcPreReleaseSuffix = rootProject.extra["nfcPreReleaseSuffix"] as String
val nfcBuildId = rootProject.extra["nfcToolsBuildId"] as String

android {
    namespace = "com.nfcbridge.toolsapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nfcbridge.tools"
        minSdk = 26
        targetSdk = 35
        versionCode = nfcVersionCode
        versionName = nfcVersionName

        buildConfigField("String", "BUILD_ID", "\"$nfcBuildId\"")
        buildConfigField("String", "BASE_VERSION_NAME", "\"$nfcVersionName\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    val hasReleaseSigning = rootProject.extra["nfcHasReleaseSigning"] as Boolean
    val isCiProduction = System.getenv("CI") == "true" && nfcPreReleaseSuffix.isEmpty()
    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(rootProject.extra["nfcKeystoreFile"] as String)
                storePassword = rootProject.extra["nfcKeystorePassword"] as String
                keyAlias = rootProject.extra["nfcKeyAlias"] as String
                keyPassword = rootProject.extra["nfcKeyPassword"] as String
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else if (!isCiProduction) {
                // Local/dev release builds sin keystore oficial usan debug.keystore para que Android permita instalarlos
                signingConfig = signingConfigs.getByName("debug")
            }
            if (nfcPreReleaseSuffix.isNotEmpty()) versionNameSuffix = "-$nfcPreReleaseSuffix"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = if (nfcPreReleaseSuffix.isNotEmpty()) "-$nfcPreReleaseSuffix+$nfcBuildId" else "+$nfcBuildId"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Configuración de versión única y nombre de APK (<app>-<version>-<abi>) para cada split ABI
val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 3)
@Suppress("UNCHECKED_CAST")
val formatNfcApkFileName = rootProject.extra["formatNfcApkFileName"] as (String, String, String?, String) -> String
android.applicationVariants.all {
    val variantBuildType = buildType.name
    outputs.map { it as com.android.build.gradle.internal.api.ApkVariantOutputImpl }.forEach { output ->
        val abi = output.getFilter(com.android.build.OutputFile.ABI)
        val abiMultiplier = abiCodes[abi] ?: 0
        output.versionCodeOverride = (android.defaultConfig.versionCode ?: 1) * 10 + abiMultiplier
        output.outputFileName = formatNfcApkFileName("nfc-bridge-tools", nfcVersionName, abi, variantBuildType)
    }
}

dependencies {
    implementation(project(":core-ui"))
    implementation(project(":core-bridge"))
    implementation(project(":core-tools"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
