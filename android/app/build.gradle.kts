import java.net.URI
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import com.google.gms.googleservices.GoogleServicesTask
import com.google.gms.googleservices.GoogleServicesPlugin
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services) apply false
}

abstract class GenerateDevLanNetworkConfig : DefaultTask() {
    @get:Input abstract val lanAddress: Property<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val template: RegularFileProperty
    @get:OutputDirectory abstract val resources: DirectoryProperty

    @TaskAction fun generate() {
        val output = resources.file("xml/debug_network_security_config.xml").get().asFile
        output.parentFile.mkdirs()
        output.writeText(template.get().asFile.readText().replace("@LAN_ADDRESS@", lanAddress.get()))
    }
}

val authEmulator = providers.environmentVariable("PAYMENTALERT_AUTH_EMULATOR").orNull == "true"
val buildProfile = providers.gradleProperty("paymentalertBuildProfile").orNull
val devLan = buildProfile == "dev-lan"
require(buildProfile == null || buildProfile in setOf("dev", "dev-lan", "firebase-only", "preview")) {
    "paymentalertBuildProfile must be dev, dev-lan, firebase-only or preview."
}
val configuredApiBase = providers.gradleProperty("paymentalertApiBaseUrl")
    .orElse(providers.environmentVariable("PAYMENTALERT_API_BASE_URL"))
    .orNull.orEmpty().trim().trimEnd('/')
val devLanRuntime = rootProject.file("../backend/build/dev-lan")
val devLanAddress = if (devLan) {
    val addressFile = devLanRuntime.resolve("lan-address.txt")
    require(addressFile.isFile) { "Missing LAN address. Run backend/scripts/start-dev-lan.ps1 first." }
    val address = providers.fileContents(layout.file(provider { addressFile })).asText.get().trim()
    val octets = address.split('.').mapNotNull { it.toIntOrNull()?.takeIf { part -> part in 0..255 } }
    require(octets.size == 4 && octets.joinToString(".") == address &&
        (octets[0] == 10 || (octets[0] == 172 && octets[1] in 16..31) ||
            (octets[0] == 192 && octets[1] == 168))) { "Invalid private Dev LAN address." }
    address
} else null
val lanApiBase = devLanAddress?.let { "https://$it:8443" }.orEmpty()
require(!devLan || configuredApiBase.isEmpty() || configuredApiBase == lanApiBase) {
    "Dev LAN only supports $lanApiBase."
}
val apiBase = if (devLan) lanApiBase else configuredApiBase
val requireGoogleServices = buildProfile in setOf("dev", "dev-lan", "firebase-only") ||
    (!authEmulator && apiBase.isNotEmpty()) ||
    providers.gradleProperty("paymentalertRequireGoogleServices").orNull == "true"
val isolatedBuild = authEmulator || buildProfile == "preview"
require(!(isolatedBuild && requireGoogleServices) && !(authEmulator && buildProfile != null)) {
    "Firebase development, Preview and Auth Emulator are separate build profiles."
}
if (isolatedBuild) {
    layout.buildDirectory.set(layout.projectDirectory.dir(if (authEmulator) "build/emulator" else "build/preview"))
}
val devLanRes = devLanRuntime.resolve("android-res")
if (devLan) {
    layout.buildDirectory.set(layout.projectDirectory.dir("build/dev-lan"))
    val caFile = devLanRes.resolve("raw/dev_lan_ca.pem")
    require(caFile.isFile) { "Missing development CA. Run backend/scripts/start-dev-lan.ps1 first." }
    val pem = caFile.readText().trim()
    require(pem.matches(Regex("-----BEGIN CERTIFICATE-----\\R[A-Za-z0-9+/=\\r\\n]+\\R-----END CERTIFICATE-----"))) {
        "Dev LAN requires one PEM certificate."
    }
    val root = caFile.inputStream().use {
        CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate
    }
    root.checkValidity()
    require(root.basicConstraints >= 0 && root.issuerX500Principal == root.subjectX500Principal) {
        "Dev LAN requires a self-issued CA certificate."
    }
    root.verify(root.publicKey)
}

val firebaseConfigDir = providers.gradleProperty("paymentalertFirebaseConfigDir")
    .orElse(providers.environmentVariable("PAYMENTALERT_FIREBASE_CONFIG_DIR"))

val releaseSigningSha256 = providers.gradleProperty("paymentalertReleaseSigningSha256")
    .orElse(providers.environmentVariable("PAYMENTALERT_RELEASE_SIGNING_SHA256"))
    .orNull?.replace(":", "")?.lowercase()
require(buildProfile != "dev" || apiBase.isNotEmpty()) { "Dev requires the HTTPS development API URL." }
require(buildProfile !in setOf("firebase-only", "preview") || apiBase.isEmpty()) {
    "Firebase-only and Preview require an empty API URL."
}

if (!isolatedBuild) {
    pluginManager.apply(libs.plugins.google.services.get().pluginId)
    extensions.configure<GoogleServicesPlugin.GoogleServicesPluginConfig> {
        missingGoogleServicesStrategy = if (requireGoogleServices) {
            GoogleServicesPlugin.MissingGoogleServicesStrategy.ERROR
        } else {
            GoogleServicesPlugin.MissingGoogleServicesStrategy.WARN
        }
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
            val value = if (buildProfile == "preview" || requireGoogleServices) ""
                else System.getenv("PAYMENTALERT_$name").orEmpty()
            require(value.matches(Regex("[a-zA-Z0-9:._-]*"))) { "Invalid PAYMENTALERT_$name" }
            if (authEmulator && name == "FIREBASE_PROJECT_ID") {
                require(value.matches(Regex("demo-[a-z0-9-]+"))) { "Auth Emulator requires a demo-* project." }
            }
            buildConfigField("String", name, "\"$value\"")
        }
        buildConfigField("boolean", "AUTH_EMULATOR_ENABLED", (System.getenv("PAYMENTALERT_AUTH_EMULATOR") == "true").toString())

        testInstrumentationRunner = "vn.paymentalert.app.LocalDatabaseTestRunner"
        val apiUri = runCatching { URI(apiBase) }.getOrNull()
        val physicalEndpoint = apiUri?.let { uri ->
            val host = uri.host?.trimEnd('.')?.lowercase()
            uri.scheme.equals("https", ignoreCase = true) && host != null &&
                host.length <= 253 && host.matches(Regex("(?:[a-z0-9-]+\\.)+[a-z][a-z0-9-]*")) &&
                host.substringAfterLast('.') !in setOf("localhost", "local") &&
                uri.rawUserInfo == null && uri.rawQuery == null &&
                uri.rawFragment == null && (uri.port == -1 || uri.port in 1..65535)
        } == true
        require(when {
            authEmulator -> apiBase == "http://10.0.2.2:8787"
            devLan -> apiBase == lanApiBase
            else -> apiBase.isEmpty() || physicalEndpoint
        }) {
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

    val debugResources = sourceSets.getByName("debug").res
    if (devLan) debugResources.srcDir(devLanRes)
    else debugResources.srcDir("src/debugNetwork/res")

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

if (devLan) androidComponents.beforeVariants { variant ->
    variant.enable = variant.buildType == "debug"
}

if (devLanAddress != null) androidComponents.onVariants { variant ->
    val networkConfig = tasks.register<GenerateDevLanNetworkConfig>("generateDevLanNetworkConfig") {
        lanAddress.set(devLanAddress)
        template.set(layout.projectDirectory.file("src/devLan/debug_network_security_config.xml"))
        resources.set(layout.buildDirectory.dir("generated/devLanNetworkConfig"))
    }
    variant.sources.res?.addGeneratedSourceDirectory(networkConfig, GenerateDevLanNetworkConfig::resources)
}

if (requireGoogleServices) androidComponents.onVariants { variant ->
    val variantName = variant.name
    val taskSuffix = variantName.replaceFirstChar(Char::uppercaseChar)
    val packageName = variant.applicationId
    val profile = buildProfile ?: "configured Firebase"
    val signing = if (variantName == "debug") android.signingConfigs.getByName("debug")
        else android.signingConfigs.findByName("release")
    val variantConfig = layout.projectDirectory.file("src/$variantName/google-services.json").asFile
    val input = firebaseConfigDir.orNull?.let { file(it).resolve("$variantName/google-services.json") } ?: variantConfig
    val processGoogleServices = tasks.named<GoogleServicesTask>("process${taskSuffix}GoogleServices") {
        val stagedConfig = temporaryDir.resolve("google-services.json")
        googleServicesJsonFiles.set(listOf(stagedConfig))
        outputs.upToDateWhen { false }
        outputs.doNotCacheIf("Validate Firebase OAuth against the current signing key") { true }
        doFirst {
            val expectedPackage = packageName.get()
            val context = "$profile/$variantName ($expectedPackage)"
            require(input.isFile) { "$context: missing Firebase config at $input. Set PAYMENTALERT_FIREBASE_CONFIG_DIR." }
            val json = input.readBytes()
            val document = runCatching { JsonSlurper().parseText(json.decodeToString().removePrefix("\uFEFF")) as? Map<*, *> }.getOrNull()
            val project = document?.get("project_info") as? Map<*, *>
            val projectNumber = project?.get("project_number") as? String
            require(project?.get("project_id") == "paymentalert-dfcad" && projectNumber?.matches(Regex("[0-9]+")) == true) {
                "$context: Firebase config must identify project paymentalert-dfcad."
            }
            val client = (document?.get("client") as? List<*>)?.filterIsInstance<Map<*, *>>()?.singleOrNull {
                val info = it["client_info"] as? Map<*, *>
                (info?.get("android_client_info") as? Map<*, *>)?.get("package_name") == expectedPackage
            }
            requireNotNull(client) { "$context: Firebase config must contain exactly one Android client for $expectedPackage." }
            val info = client["client_info"] as? Map<*, *>
            val appId = info?.get("mobilesdk_app_id") as? String
            require(appId?.matches(Regex("1:$projectNumber:android:[0-9a-f]+")) == true) {
                "$context: missing or invalid Firebase App ID."
            }
            val apiKeys = (client["api_key"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
            val apiKey = apiKeys.firstOrNull()?.get("current_key") as? String
            require(apiKey?.matches(Regex("AIza[a-zA-Z0-9_-]{35}")) == true) { "$context: missing or invalid Firebase API key." }
            val oauth = (client["oauth_client"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
            val clientIdPattern = Regex("$projectNumber-[a-zA-Z0-9_-]+\\.apps\\.googleusercontent\\.com")
            val webClient = oauth.firstOrNull { it["client_type"] == 3 }?.get("client_id") as? String
            require(webClient?.matches(clientIdPattern) == true) { "$context: missing or invalid web OAuth client (default_web_client_id)." }
            val cert = runCatching {
                val config = checkNotNull(signing)
                val store = checkNotNull(config.storeFile)
                KeyStore.getInstance(store, config.storePassword?.toCharArray())
                    .getCertificate(config.keyAlias).encoded
            }.getOrNull()
            require(cert != null) { "$context: signing certificate unavailable. Use the authorized keystore." }
            val sha1 = MessageDigest.getInstance("SHA-1").digest(cert).joinToString("") { "%02x".format(it) }
            val sha256 = MessageDigest.getInstance("SHA-256").digest(cert).joinToString("") { "%02x".format(it) }
            if (variantName == "debug") {
                require(sha256 == "718cc8aa42b2834a1364e2e6bebbc10967081c6dc2d0dc0086c2c82eb60e7c16") {
                    "$context: signing SHA-256 $sha256 differs from the authorized Firebase Debug certificate."
                }
            } else {
                require(sha256 == releaseSigningSha256) {
                    "$context: signing SHA-256 $sha256 does not match PAYMENTALERT_RELEASE_SIGNING_SHA256. Use the registered Release certificate."
                }
            }
            require(oauth.any {
                val androidInfo = it["android_info"] as? Map<*, *>
                it["client_type"] == 1 && (it["client_id"] as? String)?.matches(clientIdPattern) == true &&
                    androidInfo?.get("package_name") == expectedPackage &&
                    (androidInfo?.get("certificate_hash") as? String)?.equals(sha1, ignoreCase = true) == true
            }) { "$context: no Android OAuth client matches signing SHA-1 $sha1." }
            stagedConfig.writeBytes(json)
        }
    }
    tasks.register("preflight${taskSuffix}Firebase") {
        group = "verification"
        description = "Validate the $profile Firebase configuration and generate $variantName Google Services resources."
        dependsOn(processGoogleServices)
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
