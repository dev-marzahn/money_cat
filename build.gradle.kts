plugins {
  id("conventions.kmp-library") apply false
  id("conventions.android-app") apply false
  id("conventions.android-smoke") apply false
  id("conventions.android-smoke-test") apply false
  id("conventions.kotlin-jvm") apply false
  id("conventions.affected-check")
  alias(conventions.plugins.kotlin.compose) apply false
  alias(conventions.plugins.kotlin.serialization) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.room) apply false
}

tasks.wrapper {
  gradleVersion = conventions.versions.gradle.get()
}
