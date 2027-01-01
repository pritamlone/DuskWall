import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { load(it) }
    }
}

val keystoreProperties = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { load(it) }
    }
}

fun sanitizeGradleString(value: String?): String {
    return (value ?: "")
        .trim()
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
}

val publicDebugApk: Boolean = (findProperty("publicDebugApk") as? String)?.toBoolean() == true

val debugUnsplashAccessKey: String = if (publicDebugApk) {
    ""
} else {
    sanitizeGradleString(
        localProperties.getProperty("UNSPLASH_ACCESS_KEY")
            ?: System.getenv("DUSKWALL_DEBUG_UNSPLASH_ACCESS_KEY")
    )
}

val unsplashProxyBaseUrl: String = sanitizeGradleString(
    localProperties.getProperty("UNSPLASH_PROXY_BASE_URL")
        ?: System.getenv("DUSKWALL_UNSPLASH_PROXY_BASE_URL")
)

val releaseDateFormatted: String = LocalDate.now()
    .format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))

android {
    namespace = "com.duskwall.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.duskwall.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "3.0.0"

        buildConfigField("String", "APP_RELEASE_DATE", "\"${sanitizeGradleString(releaseDateFormatted)}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            applicationIdSuffix = ".github"
            buildConfigField("String", "DISTRIBUTION_CHANNEL", "\"github\"")
            buildConfigField("boolean", "ALLOW_GITHUB_SELF_UPDATE", "true")
        }
        create("phonepe") {
            dimension = "distribution"
            buildConfigField("String", "DISTRIBUTION_CHANNEL", "\"phonepe\"")
            buildConfigField("boolean", "ALLOW_GITHUB_SELF_UPDATE", "false")
        }
    }

    val releaseStorePath = keystoreProperties.getProperty("storeFile")
        ?: System.getenv("DUSKWALL_KEYSTORE_PATH")
    val releaseStorePassword = keystoreProperties.getProperty("storePassword")
        ?: System.getenv("DUSKWALL_KEYSTORE_PASSWORD")
    val releaseKeyAlias = keystoreProperties.getProperty("keyAlias")
        ?: System.getenv("DUSKWALL_KEY_ALIAS")
    val releaseKeyPassword = keystoreProperties.getProperty("keyPassword")
        ?: System.getenv("DUSKWALL_KEY_PASSWORD")
    val releaseKeystoreFile = releaseStorePath
        ?.takeIf { it.isNotBlank() }
        ?.let { rootProject.file(it) }
        ?.takeIf { it.exists() }
    val hasReleaseSigning = releaseKeystoreFile != null &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // Local development only: reads UNSPLASH_ACCESS_KEY from gitignored local.properties.
            buildConfigField("String", "UNSPLASH_ACCESS_KEY", "\"$debugUnsplashAccessKey\"")
            buildConfigField("String", "UNSPLASH_PROXY_BASE_URL", "\"$unsplashProxyBaseUrl\"")
        }
        release {
            // Compliance guardrail: NEVER embed a static developer Access Key in release APKs.
            buildConfigField("String", "UNSPLASH_ACCESS_KEY", "\"\"")
            buildConfigField("String", "UNSPLASH_PROXY_BASE_URL", "\"$unsplashProxyBaseUrl\"")
            if (hasReleaseSigning) {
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

    applicationVariants.all {
        val buildFlavorName = flavorName.ifBlank { "default" }
        val buildVariantName = buildType.name
        val appVersionName = versionName ?: "3.0.0"
        outputs.all {
            (this as? com.android.build.gradle.internal.api.BaseVariantOutputImpl)?.outputFileName =
                "DuskWall-$buildFlavorName-$buildVariantName-$appVersionName.apk"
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.documentfile)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.common)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.video)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
