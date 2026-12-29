plugins {
  alias(libs.plugins.androidApplication) apply false
  alias(libs.plugins.androidMultiplatformLibrary) apply false
  alias(libs.plugins.composeMultiplatform) apply false
  alias(libs.plugins.composeCompiler) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.kotlinMultiplatform) apply false
  alias(libs.plugins.kotlinx.serialization) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.room) apply false

  alias(libs.plugins.ben.manes.versions)
  alias(libs.plugins.version.catalog.update)
}

private val preRelease = Regex("""(?i)[.-](alpha|beta|rc|cr|m|eap|dev|snapshot|compat)[.\d-]*""")

private fun isPreRelease(version: String) = preRelease.containsMatchIn(version)

private fun minorOf(version: String) = version.split('.').take(2).joinToString(".")

private val composeVersion = libs.versions.composeMultiplatform.get()

private fun skipsUpdate(candidate: ModuleComponentIdentifier, currentVersion: String): Boolean {
  val isMaterial3 = candidate.group == "org.jetbrains.compose.material3" && candidate.module == "material3"
  return if (isMaterial3) {
    minorOf(candidate.version) != minorOf(composeVersion)
  } else {
    isPreRelease(candidate.version) && !isPreRelease(currentVersion)
  }
}

versionCatalogUpdate {
  sortByKey = false
  versionSelector(
    object : nl.littlerobots.vcu.plugin.resolver.ModuleVersionSelector {
      override fun select(candidate: nl.littlerobots.vcu.plugin.resolver.ModuleVersionCandidate) =
        !skipsUpdate(candidate.candidate, candidate.currentVersion)
    },
  )
}

tasks.named<com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask>("dependencyUpdates") {
  rejectVersionIf { skipsUpdate(candidate, currentVersion) }
}
