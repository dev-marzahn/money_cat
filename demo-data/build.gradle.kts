plugins {
  id("conventions.kmp-library")
}

kotlin {
  android {
    namespace = "dev.marzahn.money_cat.demo"
    minSdk = libs.versions.android.minSdk.get().toInt()
  }

  sourceSets {
    commonMain.dependencies {
      api(projects.data)
      api(conventions.koin.core)
    }
  }
}

detekt {
  baseline = file("detekt-baseline.xml")
}
