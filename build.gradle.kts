import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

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

class SourceSetFolders(val kotlin: String, val resources: String)

val multiplatformFolders = mapOf(
  "commonMain" to SourceSetFolders("src", "resources"),
  "jvmMain" to SourceSetFolders("src@jvm", "resources@jvm"),
  "androidMain" to SourceSetFolders("src@android", "resources@android"),
  "commonTest" to SourceSetFolders("test", "testResources"),
  "jvmTest" to SourceSetFolders("test@jvm", "testResources@jvm"),
  "androidHostTest" to SourceSetFolders("test@android", "testResources@android"),
)

subprojects {
  pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
    extensions.configure<KotlinMultiplatformExtension> {
      sourceSets.named { it in multiplatformFolders }.configureEach {
        val folders = multiplatformFolders.getValue(name)
        kotlin.setSrcDirs(listOf(folders.kotlin))
        resources.setSrcDirs(listOf(folders.resources))
      }
    }
  }
}
