plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "com.musicsofter"; compileSdk = 35
 defaultConfig { applicationId = "com.musicsofter"; minSdk = 26; targetSdk = 34; versionCode = 20; versionName = "0.20" }
 signingConfigs {
  getByName("debug") {
   storeFile = file(System.getenv("MUSICSOFTER_KEYSTORE_PATH") ?: "missing-signing-key.p12")
   storePassword = System.getenv("MUSICSOFTER_PASSWORD")
   keyAlias = "musicsofter"
   keyPassword = System.getenv("MUSICSOFTER_PASSWORD")
   storeType = "PKCS12"
  }
 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("org.tensorflow:tensorflow-lite:2.16.1"); testImplementation("junit:junit:4.13.2") }
