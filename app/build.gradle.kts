plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "com.musicsofter"; compileSdk = 35
 defaultConfig { applicationId = "com.musicsofter"; minSdk = 26; targetSdk = 34; versionCode = 11; versionName = "0.11" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("org.tensorflow:tensorflow-lite:2.16.1") }
