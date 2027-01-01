import com.android.build.api.dsl.ApkSigningConfig
import com.android.build.api.variant.BuildConfigField
import com.android.build.api.variant.FilterConfiguration
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import java.util.Properties

plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.android.safeargs)
    id("kotlin-parcelize")
    alias(libs.plugins.kotlin.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.aboutlibraries)
}

sealed class Version(
    private val versionOffset: Long,
    private val versionMajor: Int,
    private val versionMinor: Int,
    private val versionPatch: Int,
    private val versionBuild: Int = 0,
    private val versionType: String = ""
) {
    companion object {
        private const val MAJOR = 1_000_000L
        private const val MINOR = 100_000L
        private const val PATCH = 10_000L
        private const val VARIANT = 100L

        private const val ALPHA = 0L
        private const val BETA = 1L
        private const val RELEASE_CANDIDATE = 2L
        private const val STABLE = 3L
    }

    init {
        require(versionMajor >= 0 && versionMinor >= 0 && versionPatch >= 0 && versionBuild >= 0) {
            "Version numbers must be non-negative"
        }
    }

    class Alpha(versionMajor: Int, versionMinor: Int, versionPatch: Int, versionBuild: Int) :
        Version(ALPHA, versionMajor, versionMinor, versionPatch, versionBuild, "alpha")

    class Beta(versionMajor: Int, versionMinor: Int, versionPatch: Int, versionBuild: Int) :
        Version(BETA, versionMajor, versionMinor, versionPatch, versionBuild, "beta")

    class RC(versionMajor: Int, versionMinor: Int, versionPatch: Int, versionBuild: Int) :
        Version(RELEASE_CANDIDATE, versionMajor, versionMinor, versionPatch, versionBuild, "rc")

    class Stable(versionMajor: Int, versionMinor: Int, versionPatch: Int) :
        Version(STABLE, versionMajor, versionMinor, versionPatch)

    val name: String
        get() {
            val versionName = "${versionMajor}.${versionMinor}.${versionPatch}"
            return if (versionType.isNotEmpty()) "$versionName-${versionType}.$versionBuild" else versionName
        }

    val code: Int
        get() {
            val versionCode = versionMajor * MAJOR +
                    versionMinor * MINOR +
                    versionPatch * PATCH +
                    versionOffset * VARIANT +
                    versionBuild
            require(versionCode <= Int.MAX_VALUE) {
                "Version code exceeds Int.MAX_VALUE"
            }
            return versionCode.toInt()
        }
}

val currentVersion: Version = Version.Stable(
    versionMajor = 2,
    versionMinor = 4,
    versionPatch = 5
)
val currentVersionCode = currentVersion.code

var configuredReleaseCertSha256 = ""

android {
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    namespace = "com.msi.music"

    defaultConfig {
        minSdk = 26
        targetSdk = 36

        applicationId = namespace
        versionCode = 2450300
        versionName = "${currentVersion.name}_MSI-Dev"
        check(versionCode == currentVersionCode)

        resValue("bool", "network_features_enabled_by_default", "true")
        resValue("bool", "enable_builtin_updater", "true")
        resValue("bool", "enable_lyrically_provider", "true")
    }

    val signingProperties = getProperties("keystore.properties")

    val projectDebugKeystore = file("${rootDir}/debug.keystore")
    val defaultDebugKeystore = File(System.getProperty("user.home"), ".android/debug.keystore")

    val debugConfig = signingConfigs.create("debugConfig") {
        storeFile = if (projectDebugKeystore.exists()) projectDebugKeystore else defaultDebugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
        enableV1Signing = true
        enableV2Signing = true
        enableV3Signing = true
        enableV4Signing = true
    }

    val releaseSigning = if (System.getenv("KEYSTORE_FILE") != null) {
        signingConfigs.create("release") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = true
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
            storePassword = System.getenv("STORE_PASSWORD")
            storeFile = file(System.getenv("KEYSTORE_FILE"))
        }
    } else if (signingProperties != null) {
        signingConfigs.create("release") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = true
            keyAlias = signingProperties.property("keyAlias")
            keyPassword = signingProperties.property("keyPassword")
            storePassword = signingProperties.property("storePassword")
            storeFile = file(signingProperties.property("storeFile"))
        }
    } else {
        debugConfig
    }
    configuredReleaseCertSha256 = signingCertificateSha256(releaseSigning)
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            isJniDebuggable = false
            isPseudoLocalesEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = releaseSigning
            versionNameSuffix = "_release"
        }
        debug {
            signingConfig = debugConfig
            applicationIdSuffix = ".debug"
            versionNameSuffix = "_debug"
        }
    }
    buildFeatures {
        buildConfig = true
        resValues = true
        viewBinding = true
        compose = true
    }
    androidResources {
        generateLocaleConfig = true
    }
    val isBundleTask = gradle.startParameter.taskNames.any {
        it.contains("bundle", ignoreCase = true)
    }
    val isDebugOnlyTask = gradle.startParameter.taskNames.isNotEmpty() &&
        gradle.startParameter.taskNames.all { it.contains("Debug", ignoreCase = true) }
    val enableReleaseAbiSplits = !isBundleTask && !isDebugOnlyTask &&
        gradle.startParameter.taskNames.any {
            it.contains("Release", ignoreCase = true) ||
                it.equals("assemble", ignoreCase = true) ||
                it.endsWith(":assemble", ignoreCase = true)
        }
    splits {
        abi {
            isEnable = enableReleaseAbiSplits
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += listOf(
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST",
                "META-INF/CHANGES",
                "META-INF/README*",
                "META-INF/java.properties",
                "META-INF/androidx/*/*/LICENSE.txt",
                "META-INF/*.version",
                "META-INF/**/verification.properties",
                "META-INF/native-image/**",
                "**/module-info.class",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
                "log4j.xml"
            )
        }
    }
    lint {
        abortOnError = true
        warning += listOf("ImpliedQuantity", "Instantiatable", "MissingQuantity", "MissingTranslation")
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

androidComponents {
    val abiVersionCodeOffsets = mapOf(
        "armeabi-v7a" to 1,
        "arm64-v8a" to 2
    )
    onVariants { variant ->
        val gitHash = runGitCommand("git rev-parse --short=7 HEAD")

        val isCI = System.getenv("RELEASE_TYPE") == "CI"
        if (variant.buildType == "release") {
            variant.outputs.forEach { output ->
                if (isCI && gitHash.isNotEmpty()) {
                    val currentVersionName = output.versionName.get().substringBefore("-")
                    output.versionName.set("$currentVersionName.$gitHash")
                }
                val abiIdentifier = output.filters
                    .find { it.filterType == FilterConfiguration.FilterType.ABI }
                    ?.identifier
                val abiOffset = abiVersionCodeOffsets[abiIdentifier] ?: 0
                if (abiOffset != 0) {
                    output.versionCode.set(currentVersionCode + abiOffset)
                }
            }
        }

        variant.buildConfigFields?.putAll(
            mapOf(
                "IS_CI_BUILD" to BuildConfigField("boolean", isCI, null),
                "SIGNING_CERT_SHA256" to BuildConfigField(
                    "String",
                    "\"$configuredReleaseCertSha256\"",
                    "SHA-256 of the build signing certificate"
                )
            )
        )

        val publicProps = loadPublicProperties()
        publicProps.forEach { (key, value) ->
            variant.buildConfigFields?.put(key.toString(), BuildConfigField("String", "\"$value\"", null))
        }
    }
}

kotlin {
    compilerOptions {
        optIn.add("kotlin.RequiresOptIn")
    }
    jvmToolchain(21)
}

dependencies {
    implementation(libs.material.components)
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.concurrent.futures)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.mediarouter)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.palette)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.viewpager)
    implementation(libs.androidx.shapes)
    implementation(libs.accompanist.permissions)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.runtime.livedata)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.bundles.kotlinx)
    implementation(libs.bundles.lifecycle)
    implementation(libs.bundles.media3)
    implementation(libs.bundles.navigation)
    implementation(libs.bundles.glance)
    implementation(libs.bundles.koin)
    implementation(libs.bundles.coil)
    implementation(libs.bundles.ktor)
    implementation(libs.bundles.markwon)

    implementation(libs.room)
    ksp(libs.room.compiler)

    implementation(libs.m3color)
    implementation(libs.coil.transformations)

    implementation(libs.balloon)
    implementation(libs.scrollbar)
    implementation(libs.reorderable)
    implementation(libs.compose.markdown)
    implementation(libs.aboutlibraries)

    implementation(libs.fadingedgelayout)
    implementation(libs.advrecyclerview) {
        isTransitive = true
    }
    implementation(libs.fastscroll)

    implementation(libs.customactivityoncrash)
    implementation(libs.keyboardvisibilityevent)

    implementation(libs.taglib)
    implementation(libs.jaudiotagger)

    implementation(libs.versioncompare)
    implementation(libs.commons.text)
    implementation(libs.juniversalchardet)
}

fun signingCertificateSha256(signingConfig: ApkSigningConfig): String {
    val storeFile = signingConfig.storeFile ?: return ""
    if (!storeFile.exists()) return ""
    val storePassword = signingConfig.storePassword ?: return ""
    val keyAlias = signingConfig.keyAlias ?: return ""
    return try {
        val keyStore = KeyStore.getInstance(KeyStore.getDefaultType())
        storeFile.inputStream().use { input ->
            keyStore.load(input, storePassword.toCharArray())
        }
        val certificate = keyStore.getCertificate(keyAlias) ?: return ""
        MessageDigest.getInstance("SHA-256")
            .digest(certificate.encoded)
            .joinToString(separator = "") { String.format(Locale.US, "%02x", it) }
    } catch (_: Exception) {
        ""
    }
}

fun getProperties(fileName: String): Properties? {
    val file = rootProject.file(fileName)
    return if (file.exists()) {
        Properties().also { properties ->
            file.inputStream().use { properties.load(it) }
        }
    } else null
}

fun Properties.property(key: String) =
    this.getProperty(key) ?: "$key missing"

fun loadPublicProperties(): Properties {
    return getProperties("public.properties") ?: Properties()
}

fun runGitCommand(command: String): String {
    return try {
        providers.exec {
            commandLine(command.split(" "))
            isIgnoreExitValue = true
        }.standardOutput.asText.getOrElse("").trim()
    } catch (e: Exception) {
        ""
    }
}
