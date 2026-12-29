plugins {
  alias(libs.plugins.kotlinJvm)
  alias(libs.plugins.kotlinx.serialization)
  application
}

dependencies {
  implementation(projects.logic)
  implementation(projects.data)
  implementation(libs.koin.core)
  implementation(libs.ktor.client.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.room.runtime)
  runtimeOnly(libs.slf4j.nop)
}

kotlin {
  compilerOptions {
    allWarningsAsErrors = true
  }
}

application {
  mainClass = "dev.marzahn.money_cat.cli.MainKt"
  applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.named<JavaExec>("run") {
  workingDir = rootProject.projectDir
  standardInput = System.`in`
}
