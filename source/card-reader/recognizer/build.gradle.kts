plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "org.bridgecards.recognizer"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    androidResources { noCompress += "onnx" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    val camerax = "1.6.1"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.core:core-ktx:1.16.0")
    // Checked: 1.26.0 has no telemetry. Newer sources (1.31) add a telemetry initializer and the INTERNET permission,
    // so read the merged manifest before upgrading.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.26.0")
    testImplementation("junit:junit:4.13.2")
}
