import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
//    alias(libs.plugins.jetbrainsKotlinAndroid)
    alias(libs.plugins.ksp)
    alias(libs.plugins.compose.compiler)
}
java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Keep APKs reproducible. Android Studio requests bundleRelease for a signed AAB.
val requestedTasks = gradle.startParameter.taskNames.map { it.substringAfterLast(':') }
val bundleTasks = setOf("bundle", "bundleRelease", "packageReleaseBundle", "signReleaseBundle")
val apkTasks = setOf("assemble", "assembleRelease", "packageRelease", "installRelease", "build")
val optimizeBundle = requestedTasks.any(bundleTasks::contains)

// Both formats share the same release DEX within one Gradle invocation.
if (optimizeBundle && requestedTasks.any(apkTasks::contains)) {
    throw GradleException("Run assembleRelease and bundleRelease in separate Gradle invocations.")
}

extensions.configure<ApplicationExtension> {
    signingConfigs {
        create("release") {
            keyAlias = System.getenv("RELEASE_KEYSTORE_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            storeFile = file("../keystore.jks")
            storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
        }
    }
    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
//        includeInBundle = false
    }
    namespace = "com.surfaceocean.nexttraceroute"
    //noinspection GradleDependency
    compileSdk = 36

    defaultConfig {
        applicationId = "com.surfaceocean.nexttraceroute"
        minSdk = 24
        //noinspection OldTargetApi
        targetSdk = 36
        versionCode = 20
        versionName = "0.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

    }

    buildTypes {
        release {
            isMinifyEnabled = optimizeBundle
            isShrinkResources = optimizeBundle
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            ndk {
                debugSymbolLevel = "FULL"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true

    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Unable to strip the following libraries, packaging them as they are:
            jniLibs.keepDebugSymbols.add("**/libandroidx.graphics.path.so")
        }
    }
//    externalNativeBuild {
//        cmake {
//            path = file("src/main/cpp/CMakeLists.txt")
//            version = "3.22.1"
//        }
//    }
}

dependencies {
    implementation(libs.compose.color.picker.android)
    implementation(libs.dnsjava)
    implementation(libs.ipaddress)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.slf4j.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.compose.material.icons.core)
//    implementation(libs.androidx.ui)
//    implementation(libs.androidx.ui.graphics)
//    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.lifecycle.livedata.ktx)
//    testImplementation(libs.junit)
//    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
//    androidTestImplementation(platform(libs.androidx.compose.bom))
//    androidTestImplementation(libs.androidx.ui.test.junit4)
//    debugImplementation(libs.androidx.ui.tooling)
//    debugImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
}
