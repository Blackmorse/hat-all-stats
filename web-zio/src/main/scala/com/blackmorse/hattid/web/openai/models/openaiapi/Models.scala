package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.{JsonDecoder, JsonEncoder}

// Response of GET /v1/models
case class OpenAIModelData(id: String, created: Long, owned_by: String) derives JsonDecoder

case class OpenAIModelsResponse(data: Seq[OpenAIModelData]) derives JsonDecoder

// What /api/chatbot/models returns to the frontend
case class ChatModel(id: String, created: Long) derives JsonEncoder

object ChatModel {
  private val chatPrefixes = Seq("gpt-", "o1", "o3", "o4", "chatgpt-")

  // /v1/models also lists embedding, audio, image and moderation models, none of which can run a chat with tools
  private val nonChatMarkers = Seq("embedding", "audio", "realtime", "tts", "transcribe", "whisper",
    "image", "dall-e", "moderation", "search", "instruct", "computer-use")

  def isChatModel(id: String): Boolean = {
    val lower = id.toLowerCase
    chatPrefixes.exists(lower.startsWith) && !nonChatMarkers.exists(lower.contains)
  }

  def fromResponse(response: OpenAIModelsResponse): Seq[ChatModel] =
    response.data
      .filter(model => isChatModel(model.id))
      .sortBy(model => (-model.created, model.id))
      .map(model => ChatModel(model.id, model.created))
}
