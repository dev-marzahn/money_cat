package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.ai.HttpJevClient
import dev.marzahn.money_cat.data.ai.JevChoice
import dev.marzahn.money_cat.data.ai.JevOption
import dev.marzahn.money_cat.data.secrets.SecretName
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class HttpJevClientTest {
  private val json = headersOf(HttpHeaders.ContentType, "application/json")
  private val secrets = FakeSecretStore(mapOf(SecretName.JEV_API_KEY to "jev-key"))

  @Test
  fun choiceQuestionIsSentToSystemOneAndItsAnswerRead() = runTest {
    var body = ""
    var auth: String? = null
    var host = ""
    val client = HttpJevClient(
      MockEngine { request ->
        body = request.body.toByteArray().decodeToString()
        auth = request.headers[HttpHeaders.Authorization]
        host = request.url.host
        respond(
          """{"model":"jev-1.14","answers":{"q":{"type":"choice","choice":"7","confidence":0.93,"probabilities":{"7":0.93,"8":0.07}}},"usage":{"input_tokens":40}}""",
          HttpStatusCode.OK,
          json,
        )
      },
      secrets,
    )
    val choice = client.choose("Which category?", listOf(JevOption("7", "Groceries"), JevOption("8", "Transport")), "Money out: TESCO")
    assertEquals(JevChoice("7", 0.93), choice)
    assertEquals("api.typesafe.ai", host)
    assertEquals("Bearer jev-key", auth)
    val sent = Json.parseToJsonElement(body).jsonObject
    assertEquals("jev-latest", sent["model"]?.jsonPrimitive?.content)
    assertEquals("Money out: TESCO", sent["state"]?.jsonPrimitive?.content)
    val question = sent["questions"]!!.jsonObject["q"]!!.jsonObject
    assertEquals("choice", question["type"]?.jsonPrimitive?.content)
    assertEquals("Groceries", question["criteria"]!!.jsonObject["7"]?.jsonPrimitive?.content)
  }

  @Test
  fun noulAnswerIsTheYesProbability() = runTest {
    val client = HttpJevClient(
      MockEngine { respond("""{"answers":{"q":{"type":"noul","noul":0.88}}}""", HttpStatusCode.OK, json) },
      secrets,
    )
    assertEquals(0.88, client.yesNo("Same contract?", "…"))
  }

  @Test
  fun errorsAndMissingKeysReturnNull() = runTest {
    val failing = HttpJevClient(MockEngine { respond("""{"detail":[]}""", HttpStatusCode.UnprocessableEntity, json) }, secrets)
    assertNull(failing.yesNo("?", "…"))
    val noKey = HttpJevClient(MockEngine { error("must not be called") }, FakeSecretStore())
    assertNull(noKey.yesNo("?", "…"))
  }
}
