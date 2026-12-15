plugins {
    alias(libs.plugins.android.application)
}

// Select explicitly: -PcampusshareBackend=firebase (default) or -PcampusshareBackend=local.
// Release builds must never silently run the in-memory demo backend.
val campusshareBackend = providers.gradleProperty("campusshareBackend").orNull ?: "firebase"
require(campusshareBackend == "firebase" || campusshareBackend == "local") {
    "Invalid campusshareBackend=$campusshareBackend (expected firebase or local)"
}
if (campusshareBackend == "local" && gradle.startParameter.taskNames.any {
        it.contains("Release", ignoreCase = true) || it.endsWith(":build")
    }) {
    error("Local demo backend is for Debug only; use -PcampusshareBackend=firebase for Release")
}
if (campusshareBackend == "firebase") {
    require(file("google-services.json").isFile) {
        "Firebase build requires app/google-services.json with applicationId com.example.baocaocuoiky"
    }
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.example.baocaocuoiky"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.example.baocaocuoiky"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "CAMPUSSHARE_BACKEND", "\"$campusshareBackend\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // Thư viện tải ảnh mượt mà
    implementation("com.github.bumptech.glide:glide:4.16.0")

    // Bổ sung thư viện UI chuẩn Material Design 3 & CardView
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.cardview:cardview:1.0.0")

    // ViewModel & LiveData
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.6.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("androidx.fragment:fragment-ktx:1.6.2")

    // Phương án B: Firebase Authentication + Cloud Firestore + Firebase Storage
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.kotlinx.coroutines.play.services)
}