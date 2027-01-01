package dev.marzahn.money_cat.data.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class SystemOneRequest(
  val model: String,
  val state: String,
  val questions: Map<String, QuestionDto>,
)

@Serializable
internal data class QuestionDto(
  val type: String,
  val instructions: String,
  val criteria: Map<String, String?>,
)

@Serializable
internal data class SystemOneResponse(val answers: Map<String, AnswerDto> = emptyMap())

@Serializable
internal data class AnswerDto(
  val type: String? = null,
  val choice: JsonElement? = null,
  val confidence: Double? = null,
  val noul: Double? = null,
)
