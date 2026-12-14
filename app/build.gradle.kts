import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties()
if (keystorePropsFile.exists()) {
    keystorePropsFile.inputStream().use { keystoreProps.load(it) }
}

val releaseKeystorePath: String? =
    (System.getenv("RELEASE_KEYSTORE_PATH") ?: keystoreProps.getProperty("storeFile"))?.trim()
val releaseStorePassword: String? =
    (System.getenv("RELEASE_STORE_PASSWORD") ?: keystoreProps.getProperty("storePassword"))?.trim()
val releaseKeyAlias: String? =
    (System.getenv("RELEASE_KEY_ALIAS") ?: keystoreProps.getProperty("keyAlias"))?.trim()
val releaseKeyPassword: String? =
    (System.getenv("RELEASE_KEY_PASSWORD") ?: keystoreProps.getProperty("keyPassword"))?.trim()

val overrideVersionCode = System.getenv("RELEASE_VERSION_CODE")?.toIntOrNull()
val overrideVersionName = System.getenv("RELEASE_VERSION_NAME")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.techno.whiteboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.techno.whiteboard"
        minSdk = 26
        targetSdk = 34
        versionCode = overrideVersionCode ?: 3
        versionName = overrideVersionName ?: "1.1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (!releaseKeystorePath.isNullOrBlank() &&
                !releaseStorePassword.isNullOrBlank() &&
                !releaseKeyAlias.isNullOrBlank() &&
                !releaseKeyPassword.isNullOrBlank()
            ) {
                storeFile = rootProject.file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile?.exists() == true) {
                signingConfig = releaseSigning
            }
        }
        release {
            isMinifyEnabled = false
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile?.exists() == true) {
                signingConfig = releaseSigning
            }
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("com.google.mlkit:digital-ink-recognition:18.1.0")
    implementation("com.caverock:androidsvg-aar:1.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
}
