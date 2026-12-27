import java.net.URI
import com.google.gms.googleservices.GoogleServicesPlugin

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

googleServices {
    // A local UI/test APK can be built without access to the Firebase project.
    missingGoogleServicesStrategy = if (providers.gradleProperty("paymentalertRequireGoogleServices").orNull == "true") {
        GoogleServicesPlugin.MissingGoogleServicesStrategy.ERROR
    } else {
        GoogleServicesPlugin.MissingGoogleServicesStrategy.WARN
    }
}

composeCompiler {
    // Offline builds may lack the optional Compose stack-trace mapping tool.
    includeComposeMappingFile.set(!gradle.startParameter.isOffline)
}

android {
    namespace = "vn.paymentalert.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "vn.paymentalert.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        for (name in listOf("FIREBASE_APP_ID", "FIREBASE_API_KEY", "FIREBASE_PROJECT_ID", "GOOGLE_WEB_CLIENT_ID")) {
            val value = System.getenv("PAYMENTALERT_$name").orEmpty()
            require(value.matches(Regex("[a-zA-Z0-9:._-]*"))) { "Invalid PAYMENTALERT_$name" }
            buildConfigField("String", name, "\"$value\"")
        }
        buildConfigField("boolean", "AUTH_EMULATOR_ENABLED", (System.getenv("PAYMENTALERT_AUTH_EMULATOR") == "true").toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val apiBase = providers.gradleProperty("paymentalertApiBaseUrl")
            .orElse(providers.environmentVariable("PAYMENTALERT_API_BASE_URL"))
            .orNull.orEmpty().trim().trimEnd('/')
        val emulator = providers.environmentVariable("PAYMENTALERT_AUTH_EMULATOR").orNull == "true"
        val apiUri = runCatching { URI(apiBase) }.getOrNull()
        val physicalEndpoint = apiUri?.let { uri ->
            uri.scheme.equals("https", ignoreCase = true) && uri.host != null &&
                uri.host.trimEnd('.').lowercase() !in setOf("localhost", "10.0.2.2", "[::1]", "[::]", "0.0.0.0") &&
                !uri.host.startsWith("127.") && uri.rawUserInfo == null && uri.rawQuery == null &&
                uri.rawFragment == null && (uri.port == -1 || uri.port in 1..65535)
        } == true
        require(if (emulator) apiBase == "http://10.0.2.2:8787" else apiBase.isEmpty() || physicalEndpoint) {
            "Invalid PaymentAlert API URL. Use HTTPS for phones or the isolated Auth Emulator profile."
        }
        buildConfigField("String", "API_BASE_URL", "\"${apiUri?.toASCIIString().orEmpty()}\"")
    }

    val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    signingConfigs {
        if (!keystorePath.isNullOrBlank()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (providers.environmentVariable("PAYMENTALERT_AUTH_EMULATOR").orNull == "true") {
                buildConfigField("String", "API_BASE_URL", "\"\"")
                buildConfigField("boolean", "AUTH_EMULATOR_ENABLED", "false")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (!keystorePath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin {
        jvmToolchain(21)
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

dependencies {
    implementation(project(":engine"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.graphics)
    implementation(libs.compose.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.gson) {
        // Gson declares these static-analysis annotations as an optional module at runtime.
        exclude(group = "com.google.errorprone", module = "error_prone_annotations")
    }
    implementation(libs.google.play.billing.ktx)
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.auth)
    implementation(libs.google.identity)
    implementation(libs.kotlinx.coroutines.play.services)

    debugImplementation(libs.compose.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
