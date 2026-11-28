
import java.util.Properties

// local.properties 파일 읽기 로직
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
    id("kotlin-android-extensions")
}

android {
    buildFeatures {
        viewBinding=true
        //BuildConfig 클래스 자동 생성
        buildConfig = true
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

        // local.properties의 TOUR_API_KEY 값을 가져와 BuildConfig 클래스 변수로 등록
        val apiKey = localProperties.getProperty("TOUR_API_KEY") ?: ""
        buildConfigField("String", "TOUR_API_KEY", "\"$apiKey\"")

        // local.properties의 NAVER_MAP_CLIENT_ID 값을 AndroidManifest의 네이버 지도 키로 주입
        manifestPlaceholders["NAVER_MAP_CLIENT_ID"] =
            localProperties.getProperty("NAVER_MAP_CLIENT_ID") ?: ""

        // 네이버 Directions 5(도로 경로) API 호출용 키
        // ※ Secret이 APK에 포함되므로 실제 서비스에서는 서버를 거쳐 호출해야 함
        buildConfigField("String", "NAVER_MAP_CLIENT_ID",
            "\"${localProperties.getProperty("NAVER_MAP_CLIENT_ID") ?: ""}\"")
        buildConfigField("String", "NAVER_MAP_CLIENT_SECRET",
            "\"${localProperties.getProperty("NAVER_MAP_CLIENT_SECRET") ?: ""}\"")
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
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.preference)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // OkHttp Logging Interceptor
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Firebase BoM (버전 관리용)
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))

    // Firebase auth (데이터베이스용)
    implementation("com.google.firebase:firebase-auth")

    // Firestore (데이터베이스용)
    implementation("com.google.firebase:firebase-firestore")

    // Firebase Analytics (선택 사항)
    implementation("com.google.firebase:firebase-analytics")

    // Retrofit (HTTP 통신용)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    // Gson Converter (JSON -> Kotlin 객체 변환용)
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

    // Glide
    implementation("com.github.bumptech.glide:glide:4.16.0")

    // 네이버 지도 SDK
    implementation("com.naver.maps:map-sdk:3.23.0")
}