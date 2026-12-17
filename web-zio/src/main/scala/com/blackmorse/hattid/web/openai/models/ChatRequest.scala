package com.blackmorse.hattid.web.openai.models

import com.blackmorse.hattid.web.openai.models.openaiapi.{EasyInputMessage, InputMessage}
import zio.json.JsonDecoder

// Body of POST /api/chatbot/ask. The frontend owns the history and sends the whole conversation every time
case class ChatMessage(role: String, content: String) derives JsonDecoder

case class ChatRequest(model: String, messages: Seq[ChatMessage]) derives JsonDecoder

object ChatRequest {
  // Older messages are dropped. Note that zio-http rejects bodies larger than 100 KB with 413
  val maxMessages = 30
  val maxUserMessageLength = 4000
  val maxAssistantMessageLength = 20000

  private val modelIdPattern = "^[A-Za-z0-9._:-]{1,100}$".r

  extension (request: ChatRequest) {
    def validModel: Either[String, String] = {
      val model = request.model.trim
      if (modelIdPattern.matches(model)) Right(model) else Left("Invalid model")
    }

    // Validates the history and converts it to the Responses API input
    def toInput: Either[String, Seq[InputMessage]] = {
      // An assistant message can be empty if its stream was interrupted, it carries no information
      val messages = request.messages
        .map(m => m.copy(role = m.role.trim, content = m.content.trim))
        .filterNot(m => m.role == "assistant" && m.content.isEmpty)
        .takeRight(maxMessages)

      val invalid = messages.collectFirst {
        case ChatMessage(role, _) if role != "user" && role != "assistant" => s"Unknown role: $role"
        case ChatMessage("user", "") => "User message is empty"
        case ChatMessage("user", content) if content.length > maxUserMessageLength =>
          s"User message is longer than $maxUserMessageLength characters"
        case ChatMessage("assistant", content) if content.length > maxAssistantMessageLength =>
          s"Assistant message is longer than $maxAssistantMessageLength characters"
      }

      invalid match {
        case Some(error) => Left(error)
        case None if messages.isEmpty => Left("No messages")
        case None if messages.last.role != "user" => Left("The last message must be from the user")
        case None => Right(messages.map(m => EasyInputMessage(content = m.content, role = m.role)))
      }
    }
  }
}
