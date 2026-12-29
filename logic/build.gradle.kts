plugins {
  id("conventions.kmp-library")
}

kotlin {
  android {
    namespace = "dev.marzahn.money_cat.logic"
    minSdk = libs.versions.android.minSdk.get().toInt()
    withHostTest {}
  }

  sourceSets {
    commonMain.dependencies {
      api(libs.kotlinx.datetime)
    }
    commonTest.dependencies {
      implementation(conventions.kotlin.test)
    }
    named("androidHostTest") {
      dependencies {
        implementation(project.dependencies.platform(conventions.junit.bom))
        implementation(conventions.kotlin.test.junit5)
        runtimeOnly(conventions.junit.platform.launcher)
      }
    }
  }
}

detekt {
  baseline = file("detekt-baseline.xml")
}
