import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  val appMode = providers.gradleProperty("takeItAppMode").orElse("CUSTOMER").get()
  val appLabel = providers.gradleProperty("takeItAppLabel").orElse("Samosa Party").get()
  val appId = providers.gradleProperty("takeItAppId").orElse("com.aistudio.zipora.kxrqmt").get()
  val normalizedMode = appMode.trim().uppercase()

  defaultConfig {
    applicationId = appId
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
    val directImgBbKey = (
      providers.gradleProperty("takeItImgBbKey").orNull
        ?: System.getenv("IMGBB_API_KEY")
        ?: rootProject.file(".env").takeIf { it.exists() }?.readLines()
          ?.firstOrNull { it.trim().startsWith("IMGBB_API_KEY=") }
          ?.substringAfter("=")
        ?: project.file(".env").takeIf { it.exists() }?.readLines()
          ?.firstOrNull { it.trim().startsWith("IMGBB_API_KEY=") }
          ?.substringAfter("=")
      )
      ?.replace("\r", "")
      ?.replace("\n", "")
      ?.trim()
      ?.removePrefix("IMGBB_API_KEY=")
      ?.trim('"', '\'', ' ')
      .orEmpty()
    buildConfigField("String", "APP_BUILD_MODE", "\"$appMode\"")
    buildConfigField(
      "String",
      "DIRECT_IMGBB_API_KEY",
      "\"${directImgBbKey.replace("\\", "\\\\").replace("\"", "\\\"")}\""
    )
    resValue("string", "takeit_app_variant", appMode)
    manifestPlaceholders["appLabel"] = appLabel
    manifestPlaceholders["appIcon"] = when (normalizedMode) {
      "ADMIN" -> "@mipmap/ic_launcher_admin"
      "RIDE" -> "@mipmap/ic_launcher_ride"
      "TRANSPORT" -> "@mipmap/ic_launcher_transport"
      "DELIVERY" -> "@mipmap/ic_launcher_delivery"
      else -> "@mipmap/ic_launcher"
    }
    manifestPlaceholders["appRoundIcon"] = when (normalizedMode) {
      "ADMIN" -> "@mipmap/ic_launcher_admin_round"
      "RIDE" -> "@mipmap/ic_launcher_ride_round"
      "TRANSPORT" -> "@mipmap/ic_launcher_transport_round"
      "DELIVERY" -> "@mipmap/ic_launcher_delivery_round"
      else -> "@mipmap/ic_launcher_round"
    }
    manifestPlaceholders["paymentScheme"] = when (normalizedMode) {
      "ADMIN" -> "takeitadmin"
      "RIDE" -> "takeitride"
      "TRANSPORT" -> "takeittransport"
      "DELIVERY" -> "takeitdelivery"
      else -> "takeit"
    }

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    resValues = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.coil.gif)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
