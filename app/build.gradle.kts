plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.prayertimes"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.prayertimes.beta"
        minSdk = 24
        targetSdk = 34
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "3." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }
    buildFeatures { buildConfig = true }
    flavorDimensions += "edition"
    productFlavors {
        // পূর্ণ অ্যাপ: কাজ + নামাজ। Salat-and-todo ব্রাঞ্চে আলাদা applicationId (.beta), তাই আগের অ্যাপের পাশে বসে
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "PRAYER_ONLY", "false")
        }
        // শুধু নামাজ: গ্রাফ, নামাজের উইজেট, আযান ও রিমাইন্ডার। আলাদা অ্যাপ (পাশাপাশি ইনস্টল করা যায়)
        create("prayer") {
            dimension = "edition"
            applicationIdSuffix = ".namaz"
            buildConfigField("boolean", "PRAYER_ONLY", "true")
        }
    }
    signingConfigs {
        create("fixed") {
            storeFile = file("planner.p12")
            storePassword = "planner123"
            keyAlias = "planner"
            keyPassword = "planner123"
            storeType = "pkcs12"
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("fixed") }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
