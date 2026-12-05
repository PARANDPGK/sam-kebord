plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// A release key can be supplied through environment variables; see README.
val releaseStore: String? = System.getenv("PGK_KEYSTORE")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.pgk.keyboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pgk.keyboard"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("PGK_STORE_PASSWORD")
                keyAlias = System.getenv("PGK_KEY_ALIAS")
                keyPassword = System.getenv("PGK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Without a private key the APK is signed with the debug key so it can be installed for testing.
            signingConfig = signingConfigs.getByName(if (releaseStore != null) "release" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("junit:junit:4.13.2")
}
