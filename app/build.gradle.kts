plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
  id("org.jetbrains.kotlin.plugin.compose")
  id("org.jetbrains.kotlin.plugin.serialization")
}
android {
  namespace = "com.abdul3ziz.aircontrol"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.abdul3ziz.aircontrol"
    minSdk = 26; targetSdk = 36; versionCode = 14; versionName = "1.8.1"
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
  }
  signingConfigs {
    create("release") {
      val ks = System.getenv("KEYSTORE_PATH")
      if (ks != null) {
        storeFile = file(ks)
        storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS")
        keyPassword = System.getenv("KEY_PASSWORD")
      }
    }
  }
  buildTypes {
    release {
      isMinifyEnabled = false
      if (System.getenv("KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  buildFeatures { compose = true }
  packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
  lint { abortOnError = false }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); freeCompilerArgs.add("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api") } }
dependencies {
  implementation("com.google.guava:guava:33.4.0-android")
  implementation(project(":gestures"))
  implementation(platform("androidx.compose:compose-bom:2025.05.00"))
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.compose.ui:ui-tooling-preview")
  debugImplementation("androidx.compose.ui:ui-tooling")
  implementation("androidx.activity:activity-compose:1.10.1")
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("androidx.core:core-ktx:1.16.0")
  implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
  implementation("androidx.datastore:datastore-preferences:1.1.3")
  implementation("androidx.camera:camera-core:1.4.1")
  implementation("androidx.camera:camera-camera2:1.4.1")
  implementation("androidx.camera:camera-lifecycle:1.4.1")
  implementation("androidx.camera:camera-view:1.4.1")
  implementation("com.google.mediapipe:tasks-vision:0.10.20")
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
}
