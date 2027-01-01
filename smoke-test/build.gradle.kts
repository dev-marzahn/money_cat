plugins {
  id("conventions.android-smoke-test")
}

android {
  namespace = "dev.marzahn.money_cat.walk"
  targetProjectPath = ":androidApp"

  defaultConfig {
    minSdk = libs.versions.android.minSdk.get().toInt()
  }
  sourceSets.named("main") { kotlin.directories += "src" }
}

dependencies {
  implementation(conventions.androidx.test.ext.junit)
  implementation(conventions.androidx.test.runner)
  implementation(conventions.androidx.test.uiautomator)
}
