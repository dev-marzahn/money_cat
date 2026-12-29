import java.util.Properties

plugins {
  id("com.android.application")
  alias(conventions.plugins.kotlin.compose)
  alias(conventions.plugins.kotlin.serialization)
}

val appVersion = libs.versions.moneyCat.get()
val appVersionCode = appVersion.split('.').map { it.toIntOrNull() ?: -1 }.let { parts ->
  require(parts.size == 3 && parts[0] >= 0 && parts[1] in 0..99 && parts[2] in 0..99) {
    "The moneyCat version must be X.Y.Z with Y and Z below 100, for the versionCode; it's $appVersion"
  }
  parts[0] * 10000 + parts[1] * 100 + parts[2]
}

val localProperties = Properties().apply {
  rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val releaseSigning = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
  .associateWith { localProperties.getProperty("moneycat.signing.$it")?.takeIf { v -> v.isNotBlank() } }

dependencies {
  implementation(projects.logic)
  implementation(projects.data)

  implementation(conventions.compose.runtime)
  implementation(conventions.compose.foundation)
  implementation(conventions.compose.ui)
  implementation(conventions.compose.material3)
  implementation(conventions.compose.ui.tooling.preview)
  debugImplementation(conventions.compose.ui.tooling)
  implementation(libs.material.kolor)
  implementation(libs.androidx.navigation3.runtime)
  implementation(conventions.jetbrains.navigation3.ui)
  implementation(conventions.jetbrains.lifecycle.viewmodel.compose)
  implementation(conventions.jetbrains.lifecycle.runtime.compose)
  implementation(conventions.jetbrains.lifecycle.viewmodel.navigation3)
  implementation(conventions.androidx.activity.compose)
  implementation(conventions.koin.android)
  implementation(conventions.koin.compose)
  implementation(conventions.koin.compose.viewmodel)
  implementation(libs.androidx.work.runtime)
  implementation(libs.androidx.browser)
  implementation(conventions.kotlinx.serialization.json)

  testImplementation(conventions.kotlin.test)
  testImplementation(conventions.kotlin.test.junit)
  testImplementation(conventions.kotlinx.coroutines.test)
  testImplementation(libs.turbine)
}

android {
  namespace = "dev.marzahn.money_cat"
  compileSdk {
    version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = 1 }
  }

  defaultConfig {
    applicationId = "dev.marzahn.money_cat"
    minSdk = libs.versions.android.minSdk.get().toInt()
    targetSdk = libs.versions.android.targetSdk.get().toInt()
    versionCode = appVersionCode
    versionName = appVersion
  }
  if (releaseSigning.values.all { it != null }) {
    signingConfigs {
      create("release") {
        storeFile = rootProject.file(releaseSigning.getValue("storeFile")!!)
        storePassword = releaseSigning["storePassword"]
        keyAlias = releaseSigning["keyAlias"]
        keyPassword = releaseSigning["keyPassword"]
      }
    }
  }
  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
  buildTypes {
    debug {
      applicationIdSuffix = ".debug"
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = signingConfigs.findByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    create("phone") {
      initWith(getByName("release"))
      applicationIdSuffix = ".debug"
      signingConfig = signingConfigs.getByName("debug")
      matchingFallbacks += "release"
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
}
