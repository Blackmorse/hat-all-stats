package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.*
import zio.json.ast.Json

// Items of the `output` array of the Responses API.
// Only `message` and `function_call` are used, every other type (reasoning, web_search_call, ...) is kept as UnknownOutputItem
sealed trait OutputItem

case class Answer(content: Seq[Content]) extends OutputItem derives JsonDecoder

case class FunctionCall(arguments: String, name: String, call_id: String) extends OutputItem derives JsonDecoder

case class UnknownOutputItem(`type`: String) extends OutputItem

object OutputItem {
  implicit val decoder: JsonDecoder[OutputItem] = typed {
    case ("message", obj) => obj.as[Answer]
    case ("function_call", obj) => obj.as[FunctionCall]
    case (other, _) => Right(UnknownOutputItem(other))
  }

  private[openaiapi] def typed[T](f: PartialFunction[(String, Json.Obj), Either[String, T]]): JsonDecoder[T] =
    JsonDecoder[Json.Obj].mapOrFail { obj =>
      obj.get("type") match {
        case Some(Json.Str(tpe)) => f((tpe, obj))
        case _ => Left("Missing 'type' field")
      }
    }
}

// Content parts of a `message` output item
sealed trait Content

case class OutputText(text: String) extends Content derives JsonDecoder

case class Refusal(refusal: String) extends Content derives JsonDecoder

case class UnknownContent(`type`: String) extends Content

object Content {
  implicit val decoder: JsonDecoder[Content] = OutputItem.typed {
    case ("output_text", obj) => obj.as[OutputText]
    case ("refusal", obj) => obj.as[Refusal]
    case (other, _) => Right(UnknownContent(other))
  }
}
