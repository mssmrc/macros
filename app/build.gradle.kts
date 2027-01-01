import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Assinatura do APK. O arquivo keystore.properties fica fora do Git; sem ele, usa a chave de debug.
val assinatura = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

android {
    namespace = "io.github.mssmrc.macros"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.mssmrc.macros"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.8.0"
    }

    signingConfigs {
        if (assinatura.isNotEmpty()) create("publicacao") {
            storeFile = rootProject.file(assinatura.getProperty("arquivo"))
            storePassword = assinatura.getProperty("senha")
            keyAlias = assinatura.getProperty("alias")
            keyPassword = assinatura.getProperty("senha")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("publicacao") ?: signingConfigs.getByName("debug")
        }
        debug { applicationIdSuffix = ".debug" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(project(":nucleo"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.androidx.work)
    implementation(libs.androidx.health.connect)
    implementation(libs.play.services.auth)
    implementation(libs.zxing)
    implementation(libs.androidx.glance)
    implementation(libs.coroutines.play.services)
    implementation(libs.serialization.json)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test.junit4)
    debugImplementation(libs.compose.test.manifest)
}
