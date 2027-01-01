import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

fun loadSyncUrl(): String {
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
    namespace = "com.selahbug.wear"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.selahbug.wear"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
        buildConfigField("String", "DEFAULT_SYNC_URL", "\"${escapeBuildConfig(loadSyncUrl())}\"")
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
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (gradleProp("SELAH_KEYSTORE_FILE") != null) {
                signingConfigs.getByName("selah")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    val wearCompose = "1.4.0"
    implementation("androidx.wear.compose:compose-material:$wearCompose")
    implementation("androidx.wear.compose:compose-foundation:$wearCompose")
    implementation("androidx.wear.compose:compose-navigation:$wearCompose")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.compose.ui:ui:1.6.8")
    implementation("androidx.compose.ui:ui-tooling-preview:1.6.8")
    implementation("androidx.wear:wear:1.3.0")
    implementation("androidx.wear.tiles:tiles:1.4.0")
    implementation("androidx.wear.tiles:tiles-material:1.4.0")
    implementation("androidx.wear.protolayout:protolayout:1.2.0")
    implementation("androidx.wear.protolayout:protolayout-material:1.2.0")
    implementation("androidx.wear.protolayout:protolayout-expression:1.2.0")
    implementation("com.google.guava:guava:33.2.1-android")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.json:json:20240303")
}
