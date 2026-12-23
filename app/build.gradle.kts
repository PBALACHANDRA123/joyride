import java.net.URI
import java.security.MessageDigest
plugins { id("com.android.application") }

android {
    namespace = "inc.fun.joyride"
    compileSdk = 37
    // F-Droid requires the APK signature block to omit Play dependency metadata.
    dependenciesInfo { includeInApk = false }
    // Package native libraries unchanged so builds match with or without the NDK.
    packaging.jniLibs.keepDebugSymbols += "**/*.so"
    defaultConfig {
        applicationId = "inc.fun.joyride.pb"
        minSdk = 33
        targetSdk = 37
        versionCode = 30
        versionName = "0.1.27-pb2"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    sourceSets.named("main") {
        java.directories.add("../kernel/service/src")
        kotlin.directories.add("../kernel/service/src")
        assets.directories.add("../kernel/runtime")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    val releaseStore = providers.environmentVariable("SKYDROID_STORE").orNull
    if (releaseStore != null) {
        signingConfigs.create("prototype") {
            storeFile = file(releaseStore)
            storePassword = providers.environmentVariable("SKYDROID_PASSWORD").get()
            keyAlias = "skydroid"
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseStore != null) signingConfig = signingConfigs.getByName("prototype")
        }
        debug { applicationIdSuffix = ".debug" }
    }
}

dependencies {
    implementation("com.alphacephei:vosk-android:0.3.75")
    implementation("androidx.activity:activity:1.13.0")
    implementation("androidx.browser:browser:1.10.0")
    implementation("io.github.dokar3:quickjs-kt-android:1.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.github.webrtc-sdk:android:150.7871.10")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}

// Keep large speech weights out of Git. Source archives can include the verified ZIP.
val speechModel = file("src/main/assets/hey-bro.zip")
val prepareSpeech by tasks.registering {
    outputs.file(speechModel)
    doLast {
        val temp = temporaryDir.resolve("speech.zip")
        if (!speechModel.exists()) {
            URI("https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip")
                .toURL().openStream().use { input -> temp.outputStream().use { input.copyTo(it) } }
        }
        val candidate = if (speechModel.exists()) speechModel else temp
        val digest = MessageDigest.getInstance("SHA-256")
        candidate.inputStream().use { stream ->
            val buf = ByteArray(65536)
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        check(digest.digest().joinToString("") { "%02x".format(it) } ==
            "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498")
        if (candidate == temp) temp.copyTo(speechModel)
    }
}
tasks.named("preBuild") { dependsOn(prepareSpeech) }
