
import java.util.Properties

        plugins {
            alias(libs.plugins.android.application)
            alias(libs.plugins.jetbrains.kotlin.android)
            id("com.google.gms.google-services")
            id("kotlin-kapt")
            id("kotlin-parcelize")
            id("com.google.firebase.crashlytics")
        }

android {
    namespace = "com.ap.pautaa"
    compileSdk = 36

    androidResources {
        localeFilters += listOf("pt", "en", "fr")
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    defaultConfig {
        applicationId = "com.ap.pautaa"
        minSdk = 26
        targetSdk = 35

        versionCode = 62
        versionName = "7.3.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val localProperties = Properties()
        val localPropertiesFile = rootProject.file("local.properties")

        if (localPropertiesFile.exists()) {
            localProperties.load(localPropertiesFile.inputStream())
        }

        val geminiKey = project.findProperty("GEMINI_API_KEY") as String? ?: ""
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiKey\"")

        val visionKey =
            localProperties.getProperty("GOOGLE_CLOUD_VISION_API_KEY") ?: ""
        buildConfigField(
            "String",
            "GOOGLE_CLOUD_VISION_API_KEY",
            "\"$visionKey\""
        )

        val geminiKey1 =
            localProperties.getProperty("GEMINI_KEY_1") ?: ""
        val geminiKey2 =
            localProperties.getProperty("GEMINI_KEY_2") ?: ""
        val geminiKey3 =
            localProperties.getProperty("GEMINI_KEY_3") ?: ""
        val geminiKey4 =
            localProperties.getProperty("GEMINI_KEY_4") ?: ""

        buildConfigField("String", "GEMINI_KEY_1", "\"$geminiKey1\"")
        buildConfigField("String", "GEMINI_KEY_2", "\"$geminiKey2\"")
        buildConfigField("String", "GEMINI_KEY_3", "\"$geminiKey3\"")
        buildConfigField("String", "GEMINI_KEY_4", "\"$geminiKey4\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file("C:/Users/Admin/AndroidStudioProjects/pauta.jks")
            storePassword = "849431020Alex@"
            keyAlias = "key0"
            keyPassword = "849431020Alex@"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = signingConfigs.getByName("release")
        }

        debug {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "/META-INF/{AL2.0,LGPL2.1}"
            )
        }
    }
}

kapt {
    arguments {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
}

dependencies {

    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.gridlayout)
    implementation("androidx.activity:activity:1.8.1")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation(libs.androidx.navigation.ui.ktx)

    // Material Design
    implementation(libs.material)

    // UI
    implementation("com.airbnb.android:lottie:6.4.0")
    implementation("com.facebook.shimmer:shimmer:0.5.0")
    implementation("uk.co.samuelwall:material-tap-target-prompt:3.3.2")
    implementation("com.squareup.picasso:picasso:2.71828")

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:33.8.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-functions-ktx")
    implementation("com.google.firebase:firebase-messaging-ktx")
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")

    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:20.7.0")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Google Drive
    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0")
    implementation("com.google.api-client:google-api-client-android:2.2.0")
    implementation("com.google.http-client:google-http-client-gson:1.43.3")

    // Room
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    implementation(libs.androidx.navigation.fragment.ktx)
    kapt("androidx.room:room-compiler:2.7.1")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.8.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.10.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.10.0")

    // JSON / CSV
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.opencsv:opencsv:5.9")

    // PDF
    implementation("com.itextpdf:itextpdf:5.5.13.3")

    // Play Core
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.android.installreferrer:installreferrer:2.2")
    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
