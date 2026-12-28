package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.JsonEncoder

case class ChatGPTRequest(
                           model: String,
                           input: Seq[InputMessage],
                           stream: Boolean,
                           instructions: String,
                           tools: Seq[Tool],
                           previous_response_id: Option[String],
                           // Tool rounds continue through previous_response_id, which works only for stored responses.
                           // OpenAI keeps them in the user's account for 30 days. Organizations with Zero Data Retention
                           // can't store responses, so for them every tool round fails
                           store: Boolean = true
                         ) derives JsonEncoder

object ChatGPTRequest {
  private val tools = Tools.values.map(_.tool).toSeq

  private def instructions(teamId: Long, teamName: String) =
    "You are an expert in the online football game Hattrick.org. You know everything about it and you are ready to answer any question about it. " +
    s"The user you are talking to owns the Hattrick team named $teamName with id $teamId. Help the user with general questions about the game " +
    "as well as questions about the user's team, its players and its opponents. Call tools when needed to look up rules, teams, players, matches etc."

  def createFunctionCallResponseRequest(functionCallsResponses: Seq[FunctionCallOutput],
                                        previousResponseId: String,
                                        model: String,
                                        teamId: Long,
                                        teamName: String): ChatGPTRequest =
    ChatGPTRequest(
      model = model,
      input = functionCallsResponses,
      stream = true,
      instructions = instructions(teamId, teamName),
      tools = tools,
      previous_response_id = Some(previousResponseId)
    )

  def create(history: Seq[InputMessage], model: String, teamId: Long, teamName: String): ChatGPTRequest =
    ChatGPTRequest(
      model = model,
      input = history,
      stream = true,
      instructions = instructions(teamId, teamName),
      tools = tools,
      previous_response_id = None
    )
}
