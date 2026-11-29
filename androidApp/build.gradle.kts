import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.google.services)
}

kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_11 } }

// Private signing material stays outside the checkout. Override the path for CI or another Mac.
val releaseSigningFile = file(providers.environmentVariable("SCAM_SIGNING_PROPERTIES")
    .orElse("${System.getProperty("user.home")}/.android/scam-insurance/release-signing.properties").get())
val releaseSigning = Properties().apply {
    if (releaseSigningFile.isFile) releaseSigningFile.inputStream().use { load(it) }
}
val hasReleaseSigning = releaseSigningFile.isFile
val localConfig = Properties().apply {
    val configFile = rootProject.file("local.properties")
    if (configFile.isFile) configFile.inputStream().use { load(it) }
}
val recaptchaSiteKey = providers.environmentVariable("ANDROID_APP_CHECK_RECAPTCHA_SITE_KEY")
    .orElse(localConfig.getProperty("firebase.appCheck.recaptchaSiteKey", "")).get().trim()
require(recaptchaSiteKey.matches(Regex("[A-Za-z0-9_-]*"))) { "Invalid Android reCAPTCHA site key." }

android {
    namespace = "kg.doseeare.si"
    compileSdk = 37
    defaultConfig {
        applicationId = "kg.doseeare.si"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (hasReleaseSigning) create("release") {
            val required = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
            required.forEach { require(!releaseSigning.getProperty(it).isNullOrBlank()) { "Missing '$it' in the private release signing properties." } }
            storeFile = file(releaseSigning.getProperty("storeFile"))
            storePassword = releaseSigning.getProperty("storePassword")
            keyAlias = releaseSigning.getProperty("keyAlias")
            keyPassword = releaseSigning.getProperty("keyPassword")
        }
    }
    buildTypes { release {
        optimization { enable = false }
        if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        buildConfigField("String", "APP_CHECK_RECAPTCHA_SITE_KEY", "\"$recaptchaSiteKey\"")
    } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures { compose = true; buildConfig = true }
}

tasks.configureEach {
    val releaseSigningAvailable = hasReleaseSigning
    if (name == "assembleRelease" || name == "bundleRelease") doFirst {
        check(releaseSigningAvailable) {
            "Release signing is missing. Create ~/.android/scam-insurance/release-signing.properties " +
                "or set SCAM_SIGNING_PROPERTIES. See androidApp/release-signing.properties.example."
        }
    }
}
dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
    implementation(libs.firebase.ai)
    debugImplementation(libs.firebase.appcheck.debug)
    releaseImplementation(libs.firebase.appcheck.playintegrity)
    releaseImplementation("com.google.firebase:firebase-appcheck-recaptcha:20.1.0")
    debugImplementation(libs.compose.uiTooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.testExt.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.koin.compose)
    androidTestImplementation(libs.koin.compose.viewmodel)
}
