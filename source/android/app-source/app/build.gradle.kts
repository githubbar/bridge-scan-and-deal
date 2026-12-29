import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.leykin.cardscan"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.leykin.bridgescan"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // 64-bit phones only. -Pemulator makes a build for the emulator on a PC, signed with a throwaway key.
        ndk { abiFilters += if (project.hasProperty("emulator")) "x86_64" else "arm64-v8a" }
        versionName = "1.1.1"
    }
    // Release key: keep it out of the project. Put storeFile, storePassword, keyAlias and keyPassword into keystore.properties.
    val key = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f -> Properties().apply { f.inputStream().use(::load) } }
    if (key != null) signingConfigs.create("release") {
        storeFile = file(key.getProperty("storeFile")); storePassword = key.getProperty("storePassword")
        keyAlias = key.getProperty("keyAlias"); keyPassword = key.getProperty("keyPassword")
    }
    buildTypes.getByName("release") {
        isMinifyEnabled = true; isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        signingConfig = when { project.hasProperty("emulator") -> signingConfigs.getByName("debug"); key != null -> signingConfigs.getByName("release"); else -> null }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
dependencies {
    val camerax = "1.4.2"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.opencv:opencv:4.12.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
    // Desktop builds of the same two libraries, so tests run the phone's recognition code. 4.9.0 is the newest OpenCV desktop build there is.
    testImplementation("org.openpnp:opencv:4.9.0-0")
    testImplementation("com.microsoft.onnxruntime:onnxruntime:1.22.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1") {
        exclude(group = "org.robolectric", module = "nativeruntime-dist-compat") // tests use legacy graphics
    }
    testImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("junit:junit:4.13.2")
}
