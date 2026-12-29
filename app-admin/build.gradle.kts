plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

val ksPath = System.getenv("KEYSTORE_PATH")
val ksPassword = System.getenv("KEYSTORE_PASSWORD")
val ksAlias = System.getenv("KEY_ALIAS")
val ksKeyPassword = System.getenv("KEY_PASSWORD")
val hasPermanentSigning = !ksPath.isNullOrBlank() &&
    file(ksPath).isFile &&
    !ksPassword.isNullOrBlank() &&
    !ksAlias.isNullOrBlank() &&
    !ksKeyPassword.isNullOrBlank()
val requirePermanentSigning =
    System.getenv("REQUIRE_PERMANENT_SIGNING")?.equals("true", ignoreCase = true) == true

if (requirePermanentSigning && !hasPermanentSigning) {
    val missing = buildList {
        if (ksPath.isNullOrBlank() || !file(ksPath).isFile) add("KEYSTORE_PATH (file missing or invalid)")
        if (ksPassword.isNullOrBlank()) add("KEYSTORE_PASSWORD")
        if (ksAlias.isNullOrBlank()) add("KEY_ALIAS")
        if (ksKeyPassword.isNullOrBlank()) add("KEY_PASSWORD")
    }
    throw GradleException(
        "Permanent APK signing is required, but signing configuration is incomplete: ${missing.joinToString()}"
    )
}

android {
    namespace = "id.elvano.billing.admin"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "id.elvano.billing.admin"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
    }
    signingConfigs {
        if (hasPermanentSigning) {
            create("permanent") {
                storeFile = file(ksPath!!)
                storePassword = ksPassword
                keyAlias = ksAlias
                keyPassword = ksKeyPassword
            }
        }
    }
    buildTypes {
        debug {
            if (hasPermanentSigning) {
                signingConfig = signingConfigs.getByName("permanent")
            }
        }
        release {
            if (hasPermanentSigning) {
                signingConfig = signingConfigs.getByName("permanent")
            }
        }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":core-protocol"))
    implementation(project(":core-network"))
    implementation(project(":core-ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.zxing.core)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.websockets)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}
