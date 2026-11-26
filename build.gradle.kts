import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import java.util.concurrent.TimeUnit

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val nfcLiteVersionName: String = (
    versionProps.getProperty("LITE_VERSION_NAME")
        ?: versionProps.getProperty("VERSION_NAME")
        ?: "0.1.1"
    ).trim()
val nfcLiteVersionCode: Int = (
    versionProps.getProperty("LITE_VERSION_CODE")
        ?: versionProps.getProperty("VERSION_CODE")
        ?: "111"
    ).trim().toIntOrNull() ?: 111
val nfcToolsVersionName: String = (
    versionProps.getProperty("TOOLS_VERSION_NAME")
        ?: versionProps.getProperty("VERSION_NAME")
        ?: "0.1.1"
    ).trim()
val nfcToolsVersionCode: Int = (
    versionProps.getProperty("TOOLS_VERSION_CODE")
        ?: versionProps.getProperty("VERSION_CODE")
        ?: "111"
    ).trim().toIntOrNull() ?: 111
val nfcPreReleaseSuffix: String = (versionProps.getProperty("PRE_RELEASE_SUFFIX") ?: "").trim()

val nfcGitSha: String = try {
    val proc = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(rootProject.projectDir)
        .redirectErrorStream(true)
        .start()
    proc.waitFor(2, TimeUnit.SECONDS)
    proc.inputStream.bufferedReader().readText().trim()
        .takeIf { it.isNotEmpty() && !it.contains(" ") } ?: "nogit"
} catch (_: Exception) {
    "nogit"
}

val nfcBuildTimestamp: String = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
val customBuildId: String? = (
    providers.gradleProperty("nfc.buildId").orNull
        ?: System.getenv("NFC_BRIDGE_BUILD_ID")
    )?.trim()?.takeIf { it.isNotEmpty() }

val nfcLiteBuildId: String = customBuildId ?: "b$nfcLiteVersionCode-$nfcGitSha-$nfcBuildTimestamp"
val nfcToolsBuildId: String = customBuildId ?: "b$nfcToolsVersionCode-$nfcGitSha-$nfcBuildTimestamp"

extra["nfcLiteVersionName"] = nfcLiteVersionName
extra["nfcLiteVersionCode"] = nfcLiteVersionCode
extra["nfcLiteBuildId"] = nfcLiteBuildId
extra["nfcToolsVersionName"] = nfcToolsVersionName
extra["nfcToolsVersionCode"] = nfcToolsVersionCode
extra["nfcToolsBuildId"] = nfcToolsBuildId
extra["nfcPreReleaseSuffix"] = nfcPreReleaseSuffix

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val nfcKeystoreFile: String? = (
    System.getenv("NFC_KEYSTORE_PATH")
        ?: keystoreProps.getProperty("storeFile")
    )?.trim()?.takeIf { it.isNotEmpty() && rootProject.file(it).exists() }
val nfcKeystorePassword: String? = (
    System.getenv("NFC_KEYSTORE_PASSWORD")
        ?: keystoreProps.getProperty("storePassword")
    )?.takeIf { it.isNotEmpty() }
val nfcKeyAlias: String? = (
    System.getenv("NFC_KEY_ALIAS")
        ?: keystoreProps.getProperty("keyAlias")
    )?.trim()?.takeIf { it.isNotEmpty() }
val nfcKeyPassword: String? = (
    System.getenv("NFC_KEY_PASSWORD")
        ?: keystoreProps.getProperty("keyPassword")
    )?.takeIf { it.isNotEmpty() }

extra["nfcHasReleaseSigning"] =
    nfcKeystoreFile != null && nfcKeystorePassword != null && nfcKeyAlias != null && nfcKeyPassword != null
extra["nfcKeystoreFile"] = nfcKeystoreFile ?: ""
extra["nfcKeystorePassword"] = nfcKeystorePassword ?: ""
extra["nfcKeyAlias"] = nfcKeyAlias ?: ""
extra["nfcKeyPassword"] = nfcKeyPassword ?: ""

extra["formatNfcApkFileName"] = { appSlug: String, appVersion: String, abi: String?, buildTypeName: String ->
    val suffix = if (buildTypeName == "release") "" else "-$buildTypeName"
    if (abi.isNullOrBlank()) {
        "$appSlug-$appVersion$suffix.apk"
    } else {
        "$appSlug-$appVersion-$abi$suffix.apk"
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
}
