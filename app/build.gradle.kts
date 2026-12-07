import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "cn.zhujuedepangbai.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "cn.zhujuedepangbai.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "0.1.7"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Ship only the native runtimes we actually run on: real phones (arm64-v8a)
        // and the x86_64 desktop emulator. Dropping 32-bit arm/x86 removes ~47.5 MB
        // of sherpa-onnx binaries; add an ABI back here if a target device needs it.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

val sherpaRuntime by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
configurations.named("implementation") { extendsFrom(sherpaRuntime) }

val verifySherpaRuntime by tasks.registering {
    inputs.files(sherpaRuntime)
    doLast {
        val digest = MessageDigest.getInstance("SHA-256")
        val actual = sherpaRuntime.singleFile.inputStream().use { input ->
            DigestInputStream(input, digest).transferTo(OutputStream.nullOutputStream())
            digest.digest().joinToString("") { "%02x".format(it) }
        }
        check(actual == "7744a3a8f08f017d59c2d8ed8d9b700345561f5abe9f4e06dc6eaef3a0b977b4") {
            "Unexpected SHA-256 for sherpa-onnx 2.0.3: $actual"
        }
    }
}
tasks.matching { it.name == "preDebugBuild" || it.name == "preReleaseBuild" }
    .configureEach { dependsOn(verifySherpaRuntime) }

dependencies {
    sherpaRuntime("com.k2fsa.sherpa:sherpa-onnx-static-link-onnxruntime:2.0.3@aar")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation")
    // Explicit versions previously pulled in transitively by activity-compose (cached locally).
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM unit tests; the Android runtime provides it on device.
    testImplementation("org.json:json:20231013")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}







