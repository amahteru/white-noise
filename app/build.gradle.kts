import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProperties =
    Properties().apply {
        rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
    }

fun signingProperty(env: String, property: String): String? =
    (System.getenv(env) ?: localProperties.getProperty(property))?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.amahteru.whitenoise"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.amahteru.whitenoise"
        minSdk = 34
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    val releaseSigning =
        signingProperty("SIGNING_STORE_FILE", "signing.storeFile")?.let { storePath ->
            signingConfigs.create("release") {
                storeFile = file(storePath)
                storePassword = signingProperty("SIGNING_STORE_PASSWORD", "signing.storePassword")
                keyAlias = signingProperty("SIGNING_KEY_ALIAS", "signing.keyAlias")
                keyPassword = signingProperty("SIGNING_KEY_PASSWORD", "signing.keyPassword")
            }
        }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = releaseSigning ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    lint {
        checkReleaseBuilds = false
        disable += "GradleDependency"
        disable += "ObsoleteLintCustomCheck"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("com.google.android.material:material:1.14.0")

    implementation("com.google.dagger:hilt-android:2.60.1")
    ksp("com.google.dagger:hilt-compiler:2.60.1")

    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
