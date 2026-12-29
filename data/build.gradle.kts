import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.androidMultiplatformLibrary)
  alias(libs.plugins.ksp)
  alias(libs.plugins.room)
  alias(libs.plugins.kotlinx.serialization)
}

kotlin {
  jvm()

  android {
    namespace = "dev.marzahn.money_cat.data"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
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
      api(libs.ktor.client.core)
      api(libs.androidx.datastore.preferences)
      api(libs.kotlinx.coroutines.core)
      api(libs.androidx.room.runtime)
      implementation(libs.androidx.sqlite.bundled)
      implementation(libs.ktor.client.content.negotiation)
      implementation(libs.ktor.serialization.kotlinx.json)
      implementation(libs.ktor.client.logging)
      implementation(libs.kotlinx.serialization.json)
      implementation(libs.koin.core)
    }
    androidMain.dependencies {
      implementation(libs.ktor.client.okhttp)
      implementation(libs.tink.android)
    }
    jvmMain.dependencies {
      implementation(libs.ktor.client.okhttp)
    }
    jvmTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
      implementation(libs.ktor.client.mock)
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
