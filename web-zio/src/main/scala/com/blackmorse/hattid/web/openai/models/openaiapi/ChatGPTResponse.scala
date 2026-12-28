package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.JsonDecoder

case class ChatGPTResponse(id: String, output: Seq[OutputItem]) derives JsonDecoder

extension (response: ChatGPTResponse) {
  def getToolCalls: Seq[FunctionCall] = response.output.collect { case fc: FunctionCall => fc }

  private def contents: Seq[Content] = response.output.collect { case ans: Answer => ans.content }.flatten

  def getAnswerText: Option[String] = {
    val texts = contents.collect { case OutputText(text) => text }
    Option.when(texts.nonEmpty)(texts.mkString("\n\n"))
  }

  def getRefusal: Option[String] = {
    val refusals = contents.collect { case Refusal(refusal) => refusal }
    Option.when(refusals.nonEmpty)(refusals.mkString("\n\n"))
  }
}

// Body of non-2xx responses: {"error": {"message": "...", ...}}
case class OpenAIErrorBody(message: String) derives JsonDecoder

case class OpenAIErrorResponse(error: OpenAIErrorBody) derives JsonDecoder
