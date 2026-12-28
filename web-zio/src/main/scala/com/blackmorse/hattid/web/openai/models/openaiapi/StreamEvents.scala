package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.*
import zio.json.ast.Json
import zio.stream.ZStream

// The subset of Responses API streaming events (stream = true) that the chat needs
sealed trait OpenAIStreamEvent

object OpenAIStreamEvent {
  case class TextDelta(text: String) extends OpenAIStreamEvent

  // Sent as soon as the model starts a function call, before its arguments are streamed
  case class FunctionCallStarted(name: String) extends OpenAIStreamEvent

  // The final response with the whole output, including the function calls to run
  case class Completed(response: ChatGPTResponse) extends OpenAIStreamEvent

  case class Failed(message: String) extends OpenAIStreamEvent

  case object Ignored extends OpenAIStreamEvent

  def parse(data: String): Either[String, OpenAIStreamEvent] =
    data.fromJson[Json.Obj].flatMap { event =>
      string(event, "type") match {
        case Some("response.output_text.delta" | "response.refusal.delta") =>
          string(event, "delta").map(TextDelta(_)).toRight("Missing delta")
        case Some("response.output_item.added") =>
          obj(event, "item") match {
            case Some(item) if string(item, "type").contains("function_call") =>
              Right(FunctionCallStarted(string(item, "name").getOrElse("")))
            case _ => Right(Ignored)
          }
        // An incomplete response (e.g. max_output_tokens reached) still has a usable output
        case Some("response.completed" | "response.incomplete") =>
          event.get("response").toRight("Missing response").flatMap(_.as[ChatGPTResponse]).map(Completed(_))
        case Some("response.failed") =>
          val message = obj(event, "response").flatMap(obj(_, "error")).flatMap(string(_, "message"))
          Right(Failed(message.getOrElse("Response failed")))
        case Some("error") =>
          val message = string(event, "message").orElse(obj(event, "error").flatMap(string(_, "message")))
          Right(Failed(message.getOrElse("Unknown error")))
        case Some(_) => Right(Ignored)
        case None => Left("Missing 'type' field")
      }
    }

  private def string(json: Json.Obj, field: String): Option[String] =
    json.get(field).collect { case Json.Str(value) => value }

  private def obj(json: Json.Obj, field: String): Option[Json.Obj] =
    json.get(field).collect { case value: Json.Obj => value }
}

object ServerSentEvents {
  // Turns the lines of an SSE stream into the payloads of its `data:` fields, one element per event
  def dataPayloads[R, E](lines: ZStream[R, E, String]): ZStream[R, E, String] =
    (lines ++ ZStream.succeed(""))
      .mapAccum(Vector.empty[String]) { (dataLines, line) =>
        if (line.isEmpty) (Vector.empty, Option.when(dataLines.nonEmpty)(dataLines.mkString("\n")))
        else if (line.startsWith("data:")) (dataLines :+ line.stripPrefix("data:").stripPrefix(" "), None)
        else (dataLines, None)
      }
      .collectSome
}
