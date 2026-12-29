plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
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
    namespace = "id.elvano.billing.tv"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "id.elvano.billing.tv"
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
    packaging { resources { excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties") } }
}
dependencies {
    implementation(project(":core-protocol"))
    implementation(project(":core-network"))
    implementation(project(":core-ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.tv.foundation)
    implementation(libs.koin.android)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.websockets)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.zxing.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}
