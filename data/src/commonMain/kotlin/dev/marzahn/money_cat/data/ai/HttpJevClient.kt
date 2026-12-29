package dev.marzahn.money_cat.data.ai

import dev.marzahn.money_cat.data.secrets.SecretName
import dev.marzahn.money_cat.data.secrets.SecretStore
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

const val JEV_URL = "https://api.typesafe.ai/v1/systemone"
const val JEV_MODEL = "jev-latest"

class HttpJevClient(
  engine: HttpClientEngine,
  private val secrets: SecretStore,
  extraConfig: HttpClientConfig<*>.() -> Unit = {},
) : JevClient {
  private val http = HttpClient(engine) {
    expectSuccess = false
    install(HttpTimeout) { requestTimeoutMillis = 5_000 }
    extraConfig()
  }

  override suspend fun choose(question: String, options: List<JevOption>, context: String): JevChoice? {
    val answer = ask(QuestionDto("choice", question, options.associate { it.id to it.label }), context) ?: return null
    val id = (answer.choice as? JsonPrimitive)?.content ?: return null
    if (options.none { it.id == id }) return null
    return JevChoice(id, answer.confidence ?: return null)
  }

  override suspend fun yesNo(question: String, context: String): Double? =
    ask(QuestionDto("noul", question, mapOf("true" to "Yes", "false" to "No")), context)?.noul

  private suspend fun ask(question: QuestionDto, state: String): AnswerDto? {
    val key = secrets.get(SecretName.JEV_API_KEY)?.takeIf { it.isNotBlank() } ?: return null
    val body = json.encodeToString(SystemOneRequest.serializer(), SystemOneRequest(JEV_MODEL, state, mapOf(QUESTION_ID to question)))
    return try {
      val response = http.post(JEV_URL) {
        bearerAuth(key)
        contentType(ContentType.Application.Json)
        setBody(body)
      }
      if (!response.status.isSuccess()) return null
      json.decodeFromString(SystemOneResponse.serializer(), response.bodyAsText()).answers[QUESTION_ID]
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  private companion object {
    const val QUESTION_ID = "q"
    val json = Json { ignoreUnknownKeys = true }
  }
}
