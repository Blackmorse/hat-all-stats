package com.blackmorse.hattid.web.openai

import com.blackmorse.hattid.web.models.web.*
import zio.http.ServerSentEvent
import zio.json.*

// Server-sent events of POST /api/chatbot/ask. The SSE event type is the name in the comment, data is JSON
sealed trait ChatEvent

object ChatEvent {
  // "status": a tool is running. `tool` is stable and meant for i18n keys, `message` is an English fallback
  case class Status(tool: String, message: String) extends ChatEvent derives JsonEncoder

  // "delta": a piece of the answer text, to be appended to what was received before
  case class Delta(text: String) extends ChatEvent derives JsonEncoder

  // "done": the answer is complete. The stream ends after it
  case class Done(responseId: String) extends ChatEvent derives JsonEncoder

  // "error": the answer failed. The stream ends after it. `status` follows HTTP status semantics
  case class Error(status: Int, message: String) extends ChatEvent derives JsonEncoder

  // "ping": keeps the connection open (nginx, proxies) while tools or the model are busy
  case object Ping extends ChatEvent

  def forTool(name: String): Status = Status(name, name match {
    case "get_hattrick_rules" => "Searching the Hattrick rules"
    case "get_players" => "Looking up your players"
    case "get_matches" => "Looking up matches"
    case "get_match_details" => "Looking up match details"
    case "get_lineups" => "Looking up lineups"
    case _ => "Working on it"
  })

  def fromError(error: HattidError): Error = error match {
    case OpenAIApiError(status, message) if status >= 400 && status < 500 => Error(status, message)
    case OpenAIApiError(_, message) => Error(502, s"OpenAI error: $message")
    case OpenAIError(_) => Error(502, "Failed to communicate with OpenAI")
    case OpenAITimeoutError => Error(504, "OpenAI did not respond in time")
    case NotValidAnswerFromOpenAI(_) => Error(502, "Unexpected answer from OpenAI")
    case _ => Error(500, "Internal error")
  }

  def toServerSentEvent(event: ChatEvent): ServerSentEvent[String] = event match {
    case status: Status => ServerSentEvent(status.toJson, Some("status"))
    case delta: Delta => ServerSentEvent(delta.toJson, Some("delta"))
    case done: Done => ServerSentEvent(done.toJson, Some("done"))
    case error: Error => ServerSentEvent(error.toJson, Some("error"))
    case Ping => ServerSentEvent("{}", Some("ping"))
  }
}
