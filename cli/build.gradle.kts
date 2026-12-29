plugins {
  id("org.jetbrains.kotlin.jvm")
  alias(conventions.plugins.kotlin.serialization)
  application
}

dependencies {
  implementation(projects.logic)
  implementation(projects.data)
  implementation(conventions.koin.core)
  implementation(conventions.ktor.client.core)
  implementation(conventions.kotlinx.serialization.json)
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
