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

val nfcVersionName: String = (versionProps.getProperty("VERSION_NAME") ?: "0.1.1").trim()
val nfcVersionCode: Int = (versionProps.getProperty("VERSION_CODE") ?: "111").trim().toIntOrNull() ?: 111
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
val nfcBuildId: String = (
    providers.gradleProperty("nfc.buildId").orNull
        ?: System.getenv("NFC_BRIDGE_BUILD_ID")
        ?: "b$nfcVersionCode-$nfcGitSha-$nfcBuildTimestamp"
    ).trim()

extra["nfcVersionName"] = nfcVersionName
extra["nfcVersionCode"] = nfcVersionCode
extra["nfcPreReleaseSuffix"] = nfcPreReleaseSuffix
extra["nfcBuildId"] = nfcBuildId
extra["formatNfcApkFileName"] = { appSlug: String, abi: String?, buildTypeName: String ->
    val abiLabel = abi ?: "universal"
    val suffix = if (buildTypeName == "release") "" else "-$buildTypeName"
    "$appSlug-$nfcVersionName-$abiLabel$suffix.apk"
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
}
