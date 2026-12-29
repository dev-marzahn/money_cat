import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  id("org.jetbrains.kotlin.multiplatform")
  id("com.android.kotlin.multiplatform.library")
  alias(libs.plugins.ksp)
  alias(libs.plugins.room)
  alias(conventions.plugins.kotlin.serialization)
}

kotlin {
  jvm()

  android {
    namespace = "dev.marzahn.money_cat.data"
    compileSdk {
      version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = 1 }
    }
    minSdk = libs.versions.android.minSdk.get().toInt()
    compilerOptions {
      jvmTarget = JvmTarget.JVM_11
    }
  }

  compilerOptions {
    allWarningsAsErrors = true
    freeCompilerArgs.add("-Xexpect-actual-classes")
  }

  sourceSets {
    commonMain.dependencies {
      api(projects.logic)
      api(libs.kotlinx.datetime)
      api(conventions.ktor.client.core)
      api(libs.androidx.datastore.preferences)
      api(conventions.kotlinx.coroutines.core)
      api(libs.androidx.room.runtime)
      implementation(libs.androidx.sqlite.bundled)
      implementation(conventions.ktor.client.content.negotiation)
      implementation(conventions.ktor.serialization.kotlinx.json)
      implementation(conventions.ktor.client.logging)
      implementation(conventions.kotlinx.serialization.json)
      implementation(conventions.koin.core)
    }
    androidMain.dependencies {
      implementation(conventions.ktor.client.okhttp)
      implementation(conventions.tink.android)
    }
    jvmMain.dependencies {
      implementation(conventions.ktor.client.okhttp)
    }
    jvmTest.dependencies {
      implementation(conventions.kotlin.test)
      implementation(conventions.kotlinx.coroutines.test)
      implementation(conventions.ktor.client.mock)
      implementation(libs.androidx.room.testing)
      implementation(libs.turbine)
    }
  }
}

dependencies {
  add("kspAndroid", libs.androidx.room.compiler)
  add("kspJvm", libs.androidx.room.compiler)
}

room {
  schemaDirectory("$projectDir/schemas")
}

tasks.named<Test>("jvmTest") {
  systemProperty("room.schemaLocation", "$projectDir/schemas")
}
