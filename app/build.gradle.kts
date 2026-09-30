plugins {
    alias(libs.plugins.android.application)

    id("com.google.gms.google-services")
}

android {
    buildFeatures {
        viewBinding=true
    }

    namespace = "com.example.momentrip"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.momentrip"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // Firebase BoM (버전 관리용)
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))

    // Firestore (데이터베이스용)
    implementation("com.google.firebase:firebase-firestore")

    // Firebase Analytics (선택 사항)
    implementation("com.google.firebase:firebase-analytics")
}