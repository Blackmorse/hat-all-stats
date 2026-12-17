package com.blackmorse.hattid.web.openai

import com.blackmorse.hattid.web.models.web.{ExternalOpenAiError, NotValidAnswerFromOpenAI}
import com.blackmorse.hattid.web.openai.models.openaiapi.*
import com.blackmorse.hattid.web.openai.models.openaiapi.OpenAIStreamEvent.*
import com.blackmorse.hattid.web.service.ChppService
import com.blackmorse.hattid.web.webclients.{AccessConfig, ChppClient, CustomerConfig}
import zio.*
import zio.http.Client
import zio.stream.ZStream
import zio.test.Assertion.*
import zio.test.{test, *}

object OpenAIResponseHandlerSpec extends ZIOSpecDefault:
  private val context = ChatContext(AccessConfig("token", "secret"), "key", "gpt-test", 1L, "Team")
  private val history = Seq(EasyInputMessage("Hi", "user"))

  // The tested tool ("unknown_tool") never uses the database or calls CHPP.
  private val noDb: ULayer[ZPool[Nothing, java.sql.Connection]] =
    ZLayer.scoped(ZPool.make(ZIO.dieMessage("DB must not be used"), 0 to 1, 1.minute))

  private class FakeOpenAI(answer: ChatGPTRequest => Seq[OpenAIStreamEvent], requests: Ref[List[ChatGPTRequest]]) extends OpenAI {
    override def askStream(request: ChatGPTRequest, openaiKey: String): ZStream[Client, ExternalOpenAiError, OpenAIStreamEvent] =
      ZStream.fromZIO(requests.update(_ :+ request)).drain ++ ZStream.fromIterable(answer(request))

    override def embedding(input: String, openaiKey: String): ZIO[Client, ExternalOpenAiError, Seq[Float]] = ZIO.dieMessage("unused")

    override def models(openaiKey: String): ZIO[Client, ExternalOpenAiError, Seq[ChatModel]] = ZIO.dieMessage("unused")
  }

  private def run(answer: ChatGPTRequest => Seq[OpenAIStreamEvent]) =
    for {
      requests <- Ref.make(List.empty[ChatGPTRequest])
      exit     <- OpenAIResponseHandler.stream(history, context).runCollect
                    .provide(
                      Client.default.orDie,
                      noDb,
                      ZLayer.succeed(context.accessConfig),
                      ZLayer.succeed(CustomerConfig("test-key", "test-secret")),
                      ChppClient.make,
                      ChppService.make,
                      ZLayer.succeed[OpenAI](new FakeOpenAI(answer, requests)))
                    .exit
      sent     <- requests.get
    } yield (exit, sent)

  private val toolCall = FunctionCall("{}", "unknown_tool", "call_1")

  def spec = suite("OpenAIResponseHandlerSpec")(
    test("streams text, tool status and the answer of the next round") {
      for {
        (exit, sent) <- run { request =>
          request.previous_response_id match {
            case None => Seq(
              TextDelta("Let me check"),
              FunctionCallStarted("unknown_tool"),
              FunctionCallStarted("unknown_tool"),
              Completed(ChatGPTResponse("resp_1", Seq(Answer(Seq(OutputText("Let me check"))), toolCall))))
            case Some(_) => Seq(
              TextDelta("Done!"),
              Completed(ChatGPTResponse("resp_2", Seq(Answer(Seq(OutputText("Done!")))))))
          }
        }
      } yield assert(exit)(succeeds(equalTo(Chunk[ChatEvent](
        ChatEvent.Delta("Let me check"),
        ChatEvent.Status("unknown_tool", "Working on it"),
        ChatEvent.Delta("\n\n"),
        ChatEvent.Delta("Done!"),
        ChatEvent.Done("resp_2"))))) &&
        assert(sent.map(_.previous_response_id))(equalTo(List(None, Some("resp_1")))) &&
        assert(sent.forall(_.stream))(isTrue) &&
        assert(sent.forall(_.store))(isTrue) &&
        // The failed tool is reported to the model instead of failing the answer
        assert(sent.last.input)(equalTo(Seq(FunctionCallOutput("call_1", """{"error":"Unknown tool: unknown_tool"}"""))))
    } +
      test("tool rounds are limited") {
        for {
          (exit, sent) <- run(_ => Seq(Completed(ChatGPTResponse("resp", Seq(toolCall)))))
        } yield assert(exit)(fails(isSubtype[NotValidAnswerFromOpenAI](anything))) &&
          assert(sent.size)(equalTo(OpenAIResponseHandler.maxToolRounds + 1))
      } +
      test("stream without a completed response fails") {
        for {
          (exit, _) <- run(_ => Seq(TextDelta("Hel")))
        } yield assert(exit)(fails(isSubtype[NotValidAnswerFromOpenAI](anything)))
      }
  )
