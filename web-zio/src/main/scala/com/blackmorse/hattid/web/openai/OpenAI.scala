package com.blackmorse.hattid.web.openai

import com.blackmorse.hattid.web.models.web.{ExternalOpenAiError, NotValidAnswerFromOpenAI, OpenAIApiError, OpenAIError, OpenAITimeoutError}
import com.blackmorse.hattid.web.openai.models.openaiapi.*
import com.blackmorse.hattid.web.openai.models.openaiapi.OpenAIStreamEvent.{Completed, Failed}
import zio.http.{Body, Client, Header, MediaType, Request, Response}
import zio.json.*
import zio.stream.{ZPipeline, ZStream}
import zio.{Duration, ZIO, ZLayer, durationInt}

trait OpenAI {
  // Streams a single model response. The stream ends with OpenAIStreamEvent.Completed
  def askStream(request: ChatGPTRequest, openaiKey: String): ZStream[Client, ExternalOpenAiError, OpenAIStreamEvent]

  def embedding(input: String, openaiKey: String): ZIO[Client, ExternalOpenAiError, Seq[Float]]

  def models(openaiKey: String): ZIO[Client, ExternalOpenAiError, Seq[ChatModel]]
}

object OpenAIHttp {
  private val baseUrl = "https://api.openai.com/v1"
  // Must be the same model that embeddings/main.py used to fill hattrick.embeddings
  val embeddingModel = "text-embedding-3-small"

  // Maximum silence between two streamed events. Reasoning models can think for a while before the first token
  val streamIdleTimeout: Duration = 90.seconds
  val shortRequestTimeout: Duration = 20.seconds
}

class OpenAIHttp extends OpenAI {
  import OpenAIHttp.*

  override def askStream(request: ChatGPTRequest, openaiKey: String): ZStream[Client, ExternalOpenAiError, OpenAIStreamEvent] = {
    val httpRequest = withHeaders(Request.post(s"$baseUrl/responses", Body.fromString(request.toJson)), openaiKey)
      .addHeader(Header.Accept(MediaType.text.`event-stream`))

    ZStream.unwrapScoped[Client] {
      Client.streaming(httpRequest)
        .mapError(OpenAIError(_))
        .flatMap { response =>
          if (response.status.isSuccess) ZIO.succeed(events(response))
          else failFromBody(response)
        }
    }
      .timeoutFail(OpenAITimeoutError)(streamIdleTimeout)
  }

  private def events(response: Response): ZStream[Any, ExternalOpenAiError, OpenAIStreamEvent] =
    ServerSentEvents.dataPayloads(response.body.asStream.via(ZPipeline.utf8Decode).via(ZPipeline.splitLines))
      .mapError(OpenAIError(_))
      .filter(_ != "[DONE]")
      .mapZIO(data => ZIO.fromEither(OpenAIStreamEvent.parse(data))
        .mapError(e => NotValidAnswerFromOpenAI(s"Failed to decode stream event: $e")))
      .mapZIO {
        case Failed(message) => ZIO.fail(OpenAIApiError(500, message))
        case event => ZIO.succeed(event)
      }
      .takeUntil(_.isInstanceOf[Completed])

  override def embedding(input: String, openaiKey: String): ZIO[Client, ExternalOpenAiError, Seq[Float]] = {
    val request = EmbeddingRequest(
      model = embeddingModel,
      input = input,
      encoding_format = "float"
    )

    for {
      response  <- send(Request.post(s"$baseUrl/embeddings", Body.fromString(request.toJson)), openaiKey)
      parsed    <- decode[EmbeddingResponse](response)
      embedding <- ZIO.fromOption(parsed.data.headOption.map(_.embedding).filter(_.nonEmpty))
                     .orElseFail(NotValidAnswerFromOpenAI("Embeddings response contains no vector"))
    } yield embedding
  }

  override def models(openaiKey: String): ZIO[Client, ExternalOpenAiError, Seq[ChatModel]] =
    for {
      response <- send(Request.get(s"$baseUrl/models"), openaiKey)
      parsed   <- decode[OpenAIModelsResponse](response)
    } yield ChatModel.fromResponse(parsed)

  private def withHeaders(request: Request, openaiKey: String): Request =
    request
      .addHeader(Header.Authorization.Bearer(openaiKey))
      .addHeader(Header.ContentType(MediaType.application.json))

  private def send(request: Request, openaiKey: String): ZIO[Client, ExternalOpenAiError, Response] =
    Client.batched(withHeaders(request, openaiKey))
      .mapError(OpenAIError(_))
      .timeoutFail(OpenAITimeoutError)(shortRequestTimeout)
      .flatMap { response =>
        if (response.status.isSuccess) ZIO.succeed(response)
        else failFromBody(response)
      }

  private def failFromBody(response: Response): ZIO[Any, ExternalOpenAiError, Nothing] =
    response.body.asString
      .mapError(OpenAIError(_))
      .flatMap { body =>
        val message = body.fromJson[OpenAIErrorResponse].map(_.error.message).getOrElse(response.status.text)
        ZIO.logWarning(s"OpenAI returned ${response.status.code}: $message") *>
          ZIO.fail(OpenAIApiError(response.status.code, message))
      }

  private def decode[T: JsonDecoder](response: Response): ZIO[Any, ExternalOpenAiError, T] =
    response.body.asString
      .mapError(OpenAIError(_))
      .flatMap(body => ZIO.fromEither(body.fromJson[T]).mapError(e => NotValidAnswerFromOpenAI(s"Failed to decode response: $e")))
}

object OpenAILive {
  def make: ZLayer[Any, Nothing, OpenAI] = ZLayer.succeed {
    new OpenAIHttp
  }
}
