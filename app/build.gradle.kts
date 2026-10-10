plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.insert-koin.compiler.plugin")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "goneepic.imt"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "goneepic.imt"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.02.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.7.6")
    implementation("androidx.core:core-ktx:1.12.0")
    // Room
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    // Hilt
    implementation("com.google.dagger:hilt-android:2.59.2")
    ksp("com.google.dagger:hilt-android-compiler:2.59.2")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")
    implementation("org.meshtastic.core:ble")
    implementation("org.meshtastic.core:common")
    implementation("org.meshtastic.core:data")
    implementation("org.meshtastic.core:database")
    implementation("org.meshtastic.core:datastore")
    implementation("org.meshtastic.core:di")
    implementation("org.meshtastic.core:domain")
    implementation("org.meshtastic.core:model")
    implementation("org.meshtastic.core:network")
    implementation("org.meshtastic.core:prefs")
    implementation("org.meshtastic.core:repository")
    implementation("org.meshtastic.core:service")
    implementation("org.meshtastic.core:takserver")
    implementation("org.meshtastic:protobufs:2.8.1")
    implementation("io.insert-koin:koin-android:4.2.2")
    implementation("io.insert-koin:koin-annotations:4.2.2")
    implementation("io.insert-koin:koin-androidx-workmanager:4.2.2")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.lifecycle:lifecycle-process:2.11.0")
    implementation("com.github.mik3y:usb-serial-for-android:3.11.0")
    implementation("io.ktor:ktor-client-okhttp:3.6.0")
    implementation("io.ktor:ktor-client-content-negotiation:3.6.0")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.0")
    implementation("io.ktor:ktor-client-logging:3.6.0")
    // Debug
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}



// Hilt's bundled kotlin-metadata-jvm only reads up to Kotlin 2.3 metadata.
configurations.configureEach {
    resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.20")
}
