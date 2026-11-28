import java.util.Properties

// AGP 9 ships built-in Kotlin support: no kotlin-android plugin needed.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Release signing: keystore path and alias live in keystore.properties, kept out of git.
// Without it, debug builds still work; only release builds fail.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

// The keystore password never sits in a file: the POINCON_KEYSTORE_PASSWORD env var
// (for CI), else the macOS Keychain item stored under the "poincon-keystore" service.
val keystorePassword: String? = System.getenv("POINCON_KEYSTORE_PASSWORD")
    ?: providers.exec {
        commandLine("security", "find-generic-password", "-s", "poincon-keystore", "-w")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().ifEmpty { null }

android {
    namespace = "xyz.martelle.poincon"
    // API 37.2: Compose 1.13 compiles against 37.1 or later. Only the compile SDK; the app targets 36.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "xyz.martelle.poincon"
        // PdfRenderer.Page.getTextContents (the ticket's validity dates) is API 35.
        minSdk = 35
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.1"
        // The public repository whose GitHub releases carry the signed APKs the app updates itself from.
        buildConfigField("String", "UPDATE_REPOSITORY", "\"elythiel/poincon\"")
    }

    signingConfigs {
        create("release") {
            storeFile = keystoreProperties.getProperty("storeFile")?.let(rootProject::file)
            // keytool's PKCS12 keystores use one password for the store and the key.
            storePassword = keystorePassword
            keyAlias = keystoreProperties.getProperty("keyAlias")
            keyPassword = keystorePassword
        }
    }

    buildTypes {
        // Installed beside the release (its own data, its own name): testing never touches the real tickets.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            // R8: drops unused code and resources (the debug APK carries all of Compose and Angus Mail).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            // Angus Mail's jars each ship these legal files; the javamail.* provider files must stay.
            excludes += setOf("META-INF/LICENSE.md", "META-INF/NOTICE.md", "META-INF/LICENSE.txt", "META-INF/NOTICE.txt")
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.angus.mail)
    implementation(libs.zxing.core)
    implementation(libs.material.color.utilities)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // Android's org.json is a stub in local unit tests: use the real library there.
    testImplementation(libs.org.json)
}
