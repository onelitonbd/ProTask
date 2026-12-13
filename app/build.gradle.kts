plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val buildCode = providers.environmentVariable("PROTASK_VERSION_CODE").orElse("1").get().toInt()
val buildName = providers.environmentVariable("PROTASK_VERSION_NAME").orElse("0.1.0-prototype").get()
val stableKeystore = providers.environmentVariable("PROTASK_KEYSTORE_FILE").orNull
val stableKeystorePassword = providers.environmentVariable("PROTASK_KEYSTORE_PASSWORD").orNull
val stableKeyAlias = providers.environmentVariable("PROTASK_KEY_ALIAS").orNull
val stableKeyPassword = providers.environmentVariable("PROTASK_KEY_PASSWORD").orNull

android {
    namespace = "com.onelitonbd.protask"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.onelitonbd.protask"
        minSdk = 26
        targetSdk = 35
        versionCode = buildCode
        versionName = buildName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "boolean",
            "PROOT_BUNDLED",
            file("src/main/jniLibs/arm64-v8a/libproot_exec.so").exists().toString(),
        )
    }

    signingConfigs {
        create("stableRelease") {
            if (stableKeystore != null) {
                storeFile = file(stableKeystore)
                storePassword = stableKeystorePassword
                keyAlias = stableKeyAlias
                keyPassword = stableKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (stableKeystore != null) signingConfig = signingConfigs.getByName("stableRelease")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("org.eclipse.jgit:org.eclipse.jgit:6.10.0.202406032230-r")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}
