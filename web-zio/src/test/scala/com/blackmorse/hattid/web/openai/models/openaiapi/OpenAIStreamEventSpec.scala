package com.blackmorse.hattid.web.openai.models.openaiapi

import com.blackmorse.hattid.web.openai.models.openaiapi.OpenAIStreamEvent.*
import zio.*
import zio.stream.ZStream
import zio.test.Assertion.*
import zio.test.{test, *}

object OpenAIStreamEventSpec extends ZIOSpecDefault:
  def spec = suite("OpenAIStreamEventSpec")(
    test("SSE lines are grouped into data payloads") {
      val lines = ZStream(
        "event: response.created",
        """data: {"a":1}""",
        "",
        ": comment",
        "event: response.output_text.delta",
        """data:{"b":2}""",
        "data: second line",
        "",
        """data: {"c":3}""" // last event without a trailing blank line
      )
      for {
        payloads <- ServerSentEvents.dataPayloads(lines).runCollect
      } yield assert(payloads.toList)(equalTo(List("""{"a":1}""", "{\"b\":2}\nsecond line", """{"c":3}""")))
    } +
      test("text and refusal deltas") {
        assert(parse("""{"type":"response.output_text.delta","item_id":"msg_1","output_index":0,"content_index":0,"delta":"Hel"}"""))(
          isRight(equalTo(TextDelta("Hel")))) &&
          assert(parse("""{"type":"response.refusal.delta","delta":"No"}"""))(isRight(equalTo(TextDelta("No"))))
      } +
      test("function call start carries the tool name") {
        val added = """{"type":"response.output_item.added","output_index":1,"item":{"type":"function_call","id":"fc_1","call_id":"call_1","name":"get_players","arguments":""}}"""
        val message = """{"type":"response.output_item.added","output_index":0,"item":{"type":"message","id":"msg_1","role":"assistant","content":[]}}"""
        assert(parse(added))(isRight(equalTo(FunctionCallStarted("get_players")))) &&
          assert(parse(message))(isRight(equalTo(Ignored)))
      } +
      test("completed and incomplete responses contain the full output") {
        val response = """{"id":"resp_1","status":"completed","output":[{"type":"reasoning","id":"rs_1","summary":[]},{"type":"function_call","name":"get_matches","arguments":"{\"teamId\":1}","call_id":"call_1"}]}"""
        val expected = Completed(ChatGPTResponse("resp_1", Seq(UnknownOutputItem("reasoning"), FunctionCall("{\"teamId\":1}", "get_matches", "call_1"))))
        assert(parse(s"""{"type":"response.completed","response":$response}"""))(isRight(equalTo(expected))) &&
          assert(parse(s"""{"type":"response.incomplete","response":$response}"""))(isRight(equalTo(expected)))
      } +
      test("failures") {
        assert(parse("""{"type":"response.failed","response":{"id":"resp_1","output":[],"error":{"code":"server_error","message":"Boom"}}}"""))(
          isRight(equalTo(Failed("Boom")))) &&
          assert(parse("""{"type":"error","code":"ERR","message":"Bad","param":null}"""))(isRight(equalTo(Failed("Bad"))))
      } +
      test("other events are ignored, broken ones are rejected") {
        assert(parse("""{"type":"response.function_call_arguments.delta","delta":"{"}"""))(isRight(equalTo(Ignored))) &&
          assert(parse("""{"no_type":1}"""))(isLeft(anything)) &&
          assert(parse("not json"))(isLeft(anything))
      }
  )
