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

    defaultConfig {
        applicationId = "com.ap.pautaa"
        minSdk = 26
        targetSdk = 35
        versionCode = 61
        versionName = "7.3.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 馃敼 Limitar idiomas (mantendo apenas pt)
        resourceConfigurations += listOf("pt", "en", "fr")

        // 馃敼 Carregar chaves do local.properties
        val localProperties = Properties()
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            localProperties.load(localPropertiesFile.inputStream())
        }

        val geminiKey = project.findProperty("GEMINI_API_KEY") as String? ?: ""
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiKey\"")

        val visionKey = localProperties.getProperty("GOOGLE_CLOUD_VISION_API_KEY") ?: ""
        buildConfigField("String", "GOOGLE_CLOUD_VISION_API_KEY", "\"$visionKey\"")

        val geminiKey1 = localProperties.getProperty("GEMINI_KEY_1") ?: ""
        val geminiKey2 = localProperties.getProperty("GEMINI_KEY_2") ?: ""
        val geminiKey3 = localProperties.getProperty("GEMINI_KEY_3") ?: ""
        val geminiKey4 = localProperties.getProperty("GEMINI_KEY_4") ?: ""
        buildConfigField("String", "GEMINI_KEY_1", "\"$geminiKey1\"")
        buildConfigField("String", "GEMINI_KEY_2", "\"$geminiKey2\"")
        buildConfigField("String", "GEMINI_KEY_3", "\"$geminiKey3\"")
        buildConfigField("String", "GEMINI_KEY_4", "\"$geminiKey4\"")

        buildFeatures {
            buildConfig = true
            viewBinding = true       // 馃敼 Mais seguro que findViewById
        }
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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "/META-INF/{AL2.0,LGPL2.1}"   // 馃敼 Remove arquivos de licen莽a duplicados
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

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.gridlayout)
    implementation(libs.material)
    implementation("androidx.activity:activity:1.8.1")

    implementation("com.airbnb.android:lottie:6.4.0")
    implementation("uk.co.samuelwall:material-tap-target-prompt:3.3.2")
    implementation("com.squareup.picasso:picasso:2.71828")

    implementation(platform("com.google.firebase:firebase-bom:33.8.0"))
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.android.gms:play-services-auth:20.7.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0")
    implementation("com.google.api-client:google-api-client-android:2.2.0")
    implementation("com.google.http-client:google-http-client-gson:1.43.3")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.opencsv:opencsv:5.9")
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("com.google.firebase:firebase-functions-ktx")
    implementation("com.google.firebase:firebase-messaging-ktx")


    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("androidx.room:room-ktx:2.7.1")
    kapt("androidx.room:room-compiler:2.7.1")
    implementation(libs.androidx.navigation.ui.ktx)
    implementation("androidx.work:work-runtime-ktx:2.8.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.10.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.10.0")
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.itextpdf:itextpdf:5.5.13.3")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation("com.facebook.shimmer:shimmer:0.5.0")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}