plugins {
  id("conventions.android-app")
  id("conventions.android-smoke")
  alias(conventions.plugins.kotlin.compose)
  alias(conventions.plugins.kotlin.serialization)
}

dependencies {
  implementation(projects.logic)
  implementation(projects.data)
  debugImplementation(projects.demoData)
  "smokeImplementation"(projects.demoData)
  "smokeImplementation"(conventions.ktor.client.okhttp)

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

  testImplementation(conventions.kotlinx.coroutines.test)
  testImplementation(libs.turbine)
}

android {
  namespace = "dev.marzahn.money_cat"

  defaultConfig {
    applicationId = "dev.marzahn.money_cat"
    minSdk = libs.versions.android.minSdk.get().toInt()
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
      proguardFiles("proguard-rules.pro")
    }
    create("phone") {
      initWith(getByName("release"))
      applicationIdSuffix = ".debug"
      signingConfig = signingConfigs.getByName("debug")
      matchingFallbacks += "release"
    }
  }
  sourceSets {
    named("main") {
      manifest.srcFile("src/AndroidManifest.xml")
      kotlin.directories += "src"
      res.directories += "res"
    }
    named("debug") { kotlin.directories += "src@debug" }
    named("release") { kotlin.directories += "src@release" }
    named("smoke") { kotlin.directories += "src@smoke" }
    named("phone") {
      manifest.srcFile("src@phone/AndroidManifest.xml")
      kotlin.directories += "src@release"
    }
    named("test") { kotlin.directories += "test" }
  }
  buildFeatures {
    compose = true
  }
}

detekt {
  baseline = file("detekt-baseline.xml")
}
