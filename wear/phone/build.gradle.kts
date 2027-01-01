import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

fun isPublicRelease(): Boolean =
    (findProperty("SELAH_PUBLIC_RELEASE") as String?)?.equals("true", ignoreCase = true) == true

fun loadSyncUrl(): String {
    // Public GitHub Release APKs must never embed a private sync URL.
    if (isPublicRelease()) return ""
    val fromCli = (findProperty("SELAH_SYNC_URL") as String?)?.trim().orEmpty()
    if (fromCli.isNotEmpty()) return fromCli
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        val props = Properties()
        localFile.inputStream().use { props.load(it) }
        val fromLocal = props.getProperty("SELAH_SYNC_URL")?.trim().orEmpty()
        if (fromLocal.isNotEmpty()) return fromLocal
    }
    return ""
}

fun escapeBuildConfig(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

fun gradleProp(name: String): String? =
    (findProperty(name) as String?)?.trim()?.takeIf { it.isNotEmpty() }

android {
    namespace = "com.selahbug.phone"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.selahbug.phone"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "1.4"
        val syncUrl = escapeBuildConfig(loadSyncUrl())
        buildConfigField("String", "DEFAULT_SYNC_URL", "\"$syncUrl\"")
        buildConfigField("String", "SELAH_SYNC_URL", "\"$syncUrl\"")
    }

    signingConfigs {
        val keystoreFile = gradleProp("SELAH_KEYSTORE_FILE")
        if (keystoreFile != null) {
            create("selah") {
                storeFile = file(keystoreFile)
                storePassword = gradleProp("SELAH_KEYSTORE_PASSWORD")
                keyAlias = gradleProp("SELAH_KEY_ALIAS")
                keyPassword = gradleProp("SELAH_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (gradleProp("SELAH_KEYSTORE_FILE") != null) {
                signingConfigs.getByName("selah")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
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
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":shared"))
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.navigation:navigation-compose:2.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.json:json:20240303")

    testImplementation("junit:junit:4.13.2")
}

tasks.register("verifyPublicPhoneRelease") {
    group = "verification"
    description = "Fail if a public phone release APK contains private URLs or secrets."
    dependsOn("assembleRelease")
    doLast {
        val apk = layout.buildDirectory.file("outputs/apk/release/phone-release.apk").get().asFile
        if (!apk.exists()) {
            throw GradleException("Public release APK not found: ${apk.path}")
        }
        val forbidden = listOf(
            "script.google.com/" + "macros",
            "ntfy" + ".sh/",
            "BEGIN " + "PRIVATE KEY",
            "BEGIN RSA " + "PRIVATE KEY",
            "selah-bug-" + "signing",
            "store" + "Password",
            "android" + "debugkey"
        )
        val deploymentPrefix = "AK" + "fycbx"
        val hits = mutableListOf<String>()
        zipTree(apk).visit {
            if (!isDirectory) {
                val bytes = file.readBytes()
                val text = bytes.toString(Charsets.ISO_8859_1)
                forbidden.forEach { needle ->
                    if (text.contains(needle)) hits += "${path}: forbidden marker"
                }
                if (text.contains(deploymentPrefix)) hits += "${path}: deployment id"
            }
        }
        if (hits.isNotEmpty()) {
            throw GradleException("Public release APK contains private data:\n" + hits.joinToString("\n"))
        }
        logger.lifecycle("Public phone release APK passed secret scan: ${apk.name}")
    }
}
