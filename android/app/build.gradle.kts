plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val xClient = providers.gradleProperty("X_CLIENT_ID").orNull.orEmpty()
require(xClient.matches(Regex("[A-Za-z0-9_.=-]{0,256}")))
val approved = providers.gradleProperty("X_AUTHORIZED").orNull == "true"
val enterprise = providers.gradleProperty("X_ENTERPRISE").orNull == "true"
val keyPath = providers.environmentVariable("NEXLY_KEYSTORE").orNull
    ?: file("../../nexly.jks").takeIf { it.exists() }?.absolutePath

android {
    namespace = "app.nexly.client"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.nexly.client"
        minSdk = 26
        targetSdk = 35
        versionCode = 18
        versionName = "1.8.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "X_CLIENT_ID", "\"$xClient\"")
        buildConfigField("boolean", "X_AUTHORIZED", approved.toString())
        buildConfigField("boolean", "X_ENTERPRISE", enterprise.toString())
    }

    if (keyPath != null) {
        signingConfigs.create("production") {
            storeFile = file(keyPath)
            storePassword = providers.environmentVariable("NEXLY_STORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("NEXLY_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("NEXLY_KEY_PASSWORD").get()
        }
    }
    buildTypes {
        debug {
            // applicationIdSuffix = ".debug"  // removed so updates install over existing
            // versionNameSuffix = "-debug"
        }
        release {
            if (keyPath == null) {
                // applicationIdSuffix = ".preview"  // removed so updates install over existing
                // versionNameSuffix = "-preview"
                signingConfig = signingConfigs.getByName("debug")
            } else {
                signingConfig = signingConfigs.getByName("production")
            }
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.security:security-crypto:1.0.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.google.re2j:re2j:1.8")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
