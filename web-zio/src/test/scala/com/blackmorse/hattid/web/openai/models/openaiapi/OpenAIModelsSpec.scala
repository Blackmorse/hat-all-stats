package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.*
import zio.json.*
import zio.test.Assertion.*
import zio.test.{test, *}

object OpenAIModelsSpec extends ZIOSpecDefault:
  def spec = suite("OpenAIModelsSpec")(
    test("response with reasoning, message and function call items is decoded") {
      val json =
        """{
          |  "id": "resp_1",
          |  "object": "response",
          |  "output": [
          |    {"id": "rs_1", "type": "reasoning", "summary": []},
          |    {"id": "msg_1", "type": "message", "role": "assistant", "status": "completed",
          |     "content": [
          |       {"type": "output_text", "text": "Hello", "annotations": []},
          |       {"type": "refusal", "refusal": "No"},
          |       {"type": "something_new"}
          |     ]},
          |    {"id": "fc_1", "type": "function_call", "name": "get_players", "arguments": "{}", "call_id": "call_1", "status": "completed"}
          |  ]
          |}""".stripMargin

      val decoded = json.fromJson[ChatGPTResponse]
      assert(decoded.map(_.getAnswerText))(isRight(equalTo(Some("Hello")))) &&
        assert(decoded.map(_.getRefusal))(isRight(equalTo(Some("No")))) &&
        assert(decoded.map(_.getToolCalls))(isRight(equalTo(Seq(FunctionCall("{}", "get_players", "call_1"))))) &&
        assert(decoded.map(_.output.head))(isRight(equalTo(UnknownOutputItem("reasoning"))))
    } +
      test("only chat models are returned, newest first") {
        val json =
          """{"object": "list", "data": [
            |  {"id": "gpt-4o", "object": "model", "created": 100, "owned_by": "system"},
            |  {"id": "text-embedding-3-small", "object": "model", "created": 300, "owned_by": "system"},
            |  {"id": "gpt-4o-realtime-preview", "object": "model", "created": 400, "owned_by": "system"},
            |  {"id": "whisper-1", "object": "model", "created": 50, "owned_by": "system"},
            |  {"id": "o3-mini", "object": "model", "created": 200, "owned_by": "system"},
            |  {"id": "dall-e-3", "object": "model", "created": 10, "owned_by": "system"}
            |]}""".stripMargin

        val models = json.fromJson[OpenAIModelsResponse].map(ChatModel.fromResponse)
        assert(models)(isRight(equalTo(Seq(ChatModel("o3-mini", 200), ChatModel("gpt-4o", 100)))))
      } +
      test("error body is decoded") {
        val json = """{"error": {"message": "Incorrect API key provided", "type": "invalid_request_error", "code": "invalid_api_key"}}"""
        assert(json.fromJson[OpenAIErrorResponse].map(_.error.message))(isRight(equalTo("Incorrect API key provided")))
      } +
      test("strict tool schema lists all properties as required, optional ones as nullable") {
        val json = Tools.GetMatches.tool.toJson
        assert(json)(containsString("\"required\":[\"teamId\",\"matchTypes\",\"status\",\"limit\"]")) &&
          assert(json)(containsString("\"additionalProperties\":false")) &&
          assert(json)(containsString("\"strict\":true")) &&
          assert(json)(containsString("\"teamId\":{\"type\":\"integer\",\"description\":\"Team id\"}")) &&
          assert(json)(containsString("\"type\":[\"array\",\"null\"]")) &&
          assert(json)(containsString("\"items\":{\"type\":\"string\",\"enum\":[\"league\",\"qualification\",\"cup\"")) &&
          assert(json)(containsString("\"enum\":[\"played\",\"upcoming\",\"all\"]")) &&
          assert(json)(containsString("\"limit\":{\"type\":[\"integer\",\"null\"]"))
      } +
      test("every tool has a strict schema and a status message") {
        val tools = Tools.values.map(_.tool).toSeq
        assert(tools.map(_.name))(contains("get_lineups")) &&
          assert(tools.forall(t => t.strict && t.parameters.required == t.parameters.properties.keys.toSeq))(isTrue) &&
          assert(tools.map(t => com.blackmorse.hattid.web.openai.ChatEvent.forTool(t.name).message))(not(contains("Working on it")))
      } +
      test("tool arguments with nulls are decoded") {
        import com.blackmorse.hattid.web.openai.models.tools.GetMatchesRequest
        val json = """{"teamId": 5, "matchTypes": null, "status": "upcoming", "limit": null}"""
        assert(json.fromJson[GetMatchesRequest])(isRight(equalTo(GetMatchesRequest(5L, None, "upcoming", None))))
      }
  )
