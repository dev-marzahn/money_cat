package dev.marzahn.money_cat.cli

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.bodyAsText
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

val RAW_DIR = File("cli/out/raw")

private val MASKED_KEYS = setOf("iban", "bban", "scan", "ownerName", "resourceId", "maskedPan", "msisdn")
private val ACCOUNT_OBJECTS = setOf("creditorAccount", "debtorAccount")

private val pretty = Json { prettyPrint = true }

val RawRecorder = createClientPlugin("RawRecorder") {
  onResponse { response ->
    val path = response.call.request.url.encodedPath
    if ("/token/" in path) return@onResponse
    val endpoint = endpointName(path) ?: return@onResponse
    val text = response.bodyAsText()
    val masked = runCatching { pretty.encodeToString(JsonElement.serializer(), mask(Json.parseToJsonElement(text))) }
      .getOrElse { return@onResponse }
    RAW_DIR.mkdirs()
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
    File(RAW_DIR, "$stamp-$endpoint.json").writeText(masked)
  }
}

internal fun endpointName(path: String): String? {
  val segments = path.trim('/').split('/')
  return when {
    "accounts" in segments -> segments.last().ifEmpty { "account" }
    "requisitions" in segments -> "requisition"
    "agreements" in segments -> "agreement"
    "institutions" in segments -> "institutions"
    else -> null
  }
}

internal fun mask(element: JsonElement, inAccount: Boolean = false): JsonElement = when (element) {
  is JsonObject -> JsonObject(
    element.mapValues { (key, value) ->
      when {
        key in MASKED_KEYS || (inAccount && value is JsonPrimitive) -> JsonPrimitive("***")
        else -> mask(value, inAccount || key in ACCOUNT_OBJECTS)
      }
    },
  )
  is JsonArray -> JsonArray(element.map { mask(it, inAccount) })
  else -> element
}
