package com.blackmorse.hattid.web.openai

import chpp.commonmodels.MatchType
import chpp.matchdetails.models.{Arena, Booking, BookingType, Goal, HomeAwayTeam, Injury, InjuryType, Match, MatchDetails, WeatherId}
import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.openai.{HattrickRulesRequest, MatchPlayersRequest, TeamRecentMatchesRequest}
import com.blackmorse.hattid.web.models.web.*
import com.blackmorse.hattid.web.openai.models.{ToolLineups, ToolMatches, ToolPlayer}
import com.blackmorse.hattid.web.openai.models.openaiapi.*
import com.blackmorse.hattid.web.openai.models.tools.{GetHattrickRulesRequest, GetLineupsRequest, GetMatchDetailsRequest, GetMatchesRequest}
import com.blackmorse.hattid.web.service.ChppService
import com.blackmorse.hattid.web.webclients.AccessConfig
import zio.{Clock, Ref, ZIO}
import zio.http.Client
import zio.json.*
import zio.json.ast.Json
import zio.stream.ZStream

import java.util.Date

object MatchDetailsExt {
  implicit val dateEncoder: JsonEncoder[Date] = JsonEncoder[Long].contramap(_.getTime)
  implicit val matchTypeJsonEncoder: JsonEncoder[MatchType.Value] =
    JsonEncoder[String].contramap(_.toString)

  implicit val weatherJsonEncoder: JsonEncoder[WeatherId.Value] =
    JsonEncoder[String].contramap(_.toString)
  implicit val bookingTypeJsonEncoder: JsonEncoder[BookingType.Value] =
    JsonEncoder[String].contramap(_.toString)
  implicit val injuryTypeJsonEncoder: JsonEncoder[InjuryType.Value] =
    JsonEncoder[String].contramap(_.toString)

  implicit val homeAwayTeamJsonEncoder: JsonEncoder[HomeAwayTeam] = DeriveJsonEncoder.gen[HomeAwayTeam]
  implicit val arenaJsonEncoder: JsonEncoder[Arena] = DeriveJsonEncoder.gen[Arena]
  implicit val goalJsonEncoder: JsonEncoder[Goal] = DeriveJsonEncoder.gen[Goal]
  implicit val injuryJsonEncoder: JsonEncoder[Injury] = DeriveJsonEncoder.gen[Injury]
  implicit val bookingJsonEncoder: JsonEncoder[Booking] = DeriveJsonEncoder.gen[Booking]
  implicit val matchJsonEncoder: JsonEncoder[Match] = DeriveJsonEncoder.gen[Match]
  implicit val matchDetailsJsonEncoder: JsonEncoder[MatchDetails] = DeriveJsonEncoder.gen[MatchDetails]
}

case class ChatContext(accessConfig: AccessConfig,
                       openaiKey: String,
                       model: String,
                       teamId: Long,
                       teamName: String)

object OpenAIResponseHandler {
  type ToolEnv = Client & ClickhousePool & OpenAI & ChppService

  // Upper bound on model -> tools -> model round trips for a single question
  val maxToolRounds = 10
  private val toolsParallelism = 4

  // Streams the answer to `history`, running the tools that the model requests in between
  def stream(history: Seq[InputMessage], context: ChatContext): ZStream[ToolEnv, HattidError, ChatEvent] =
    modelRound(ChatGPTRequest.create(history, context.model, context.teamId, context.teamName), context, round = 1)

  private def modelRound(request: ChatGPTRequest, context: ChatContext, round: Int): ZStream[ToolEnv, HattidError, ChatEvent] =
    ZStream.unwrap {
      for {
        openAI    <- ZIO.service[OpenAI]
        completed <- Ref.make(Option.empty[ChatGPTResponse])
      } yield {
        val modelEvents = openAI.askStream(request, context.openaiKey)
          .tap {
            case OpenAIStreamEvent.Completed(response) => completed.set(Some(response))
            case _ => ZIO.unit
          }
          // One status per tool and round, even if the model calls the same tool several times
          .mapAccum(Set.empty[String]) {
            case (announced, OpenAIStreamEvent.TextDelta(text)) => (announced, Some(ChatEvent.Delta(text)))
            case (announced, OpenAIStreamEvent.FunctionCallStarted(name)) if !announced.contains(name) =>
              (announced + name, Some(ChatEvent.forTool(name)))
            case (announced, _) => (announced, None)
          }
          .collectSome

        modelEvents ++ ZStream.unwrap(completed.get.flatMap {
          case None => ZIO.fail(NotValidAnswerFromOpenAI("Stream ended without a completed response"))
          case Some(response) => afterResponse(response, context, round)
        })
      }
    }

  private def afterResponse(response: ChatGPTResponse, context: ChatContext, round: Int): ZIO[ToolEnv, HattidError, ZStream[ToolEnv, HattidError, ChatEvent]] = {
    val toolCalls = response.getToolCalls
    val hasText = response.getAnswerText.isDefined || response.getRefusal.isDefined

    if (toolCalls.isEmpty) {
      // The text (or the refusal) has already been streamed as deltas
      if (hasText) ZIO.succeed(ZStream.succeed(ChatEvent.Done(response.id)))
      else ZIO.fail(NotValidAnswerFromOpenAI("Answer contains neither output_text nor function_call"))
    } else if (round > maxToolRounds) {
      ZIO.fail(NotValidAnswerFromOpenAI(s"Model requested tools more than $maxToolRounds times"))
    } else {
      for {
        _       <- ZIO.logDebug(s"Round $round, tools requested: ${toolCalls.map(_.name).mkString(", ")}")
        outputs <- ZIO.foreachPar(toolCalls)(runTool(_, context)).withParallelism(toolsParallelism)
      } yield {
        val request = ChatGPTRequest.createFunctionCallResponseRequest(
          functionCallsResponses = outputs,
          previousResponseId = response.id,
          model = context.model,
          teamId = context.teamId,
          teamName = context.teamName
        )
        // A comment streamed before the tool calls must not stick to the text of the next round
        val separator = if (hasText) ZStream.succeed(ChatEvent.Delta("\n\n")) else ZStream.empty
        separator ++ modelRound(request, context, round + 1)
      }
    }
  }

  // Tool failures are returned to the model as {"error": "..."}, so it can recover or explain the problem to the user
  private def runTool(call: FunctionCall, context: ChatContext): ZIO[ToolEnv, Nothing, FunctionCallOutput] =
    callTool(call, context)
      .catchAll(error =>
        ZIO.logWarning(s"Tool ${call.name} failed: $error")
          .as(Json.Obj("error" -> Json.Str(toolErrorMessage(error))).toJson))
      .map(output => FunctionCallOutput(call.call_id, output))

  private def callTool(call: FunctionCall, context: ChatContext): ZIO[ToolEnv, HattidError, String] =
    call.name match {
      case "get_hattrick_rules" =>
        for {
          request    <- parseArguments[GetHattrickRulesRequest](call)
          openAI     <- ZIO.service[OpenAI]
          embeddings <- openAI.embedding(request.query, context.openaiKey)
          texts      <- HattrickRulesRequest.execute(embeddings)
        } yield texts.mkString("\n\n")

      case "get_players" =>
        for {
          chppService <- ZIO.service[ChppService]
          players     <- chppService.players(accessConfig = context.accessConfig, teamId = context.teamId)
        } yield players.team.playerList.map(ToolPlayer.fromChppPlayer).toJson

      case "get_matches" =>
        for {
          request     <- parseArguments[GetMatchesRequest](call)
          chppService <- ZIO.service[ChppService]
          matches     <- chppService.matches(teamId = request.teamId)
          now         <- Clock.currentDateTime.map(dateTime => Date.from(dateTime.toInstant))
          toolMatches <- ZIO.fromEither(ToolMatches.fromChpp(matches, request, now)).mapError(BadRequestError(_))
        } yield toolMatches.toJson

      case "get_lineups" =>
        for {
          request <- parseArguments[GetLineupsRequest](call)
          count   <- if (request.count >= 1 && request.count <= ToolLineups.maxCount) ZIO.succeed(request.count)
                     else ZIO.fail(BadRequestError(s"count must be from 1 to ${ToolLineups.maxCount}"))
          matches <- TeamRecentMatchesRequest.execute(request.teamId, count)
          players <- MatchPlayersRequest.execute(request.teamId, matches)
        } yield ToolLineups.fromRows(request.teamId, matches, players).toJson

      case "get_match_details" =>
        for {
          request      <- parseArguments[GetMatchDetailsRequest](call)
          chppService  <- ZIO.service[ChppService]
          matchDetails <- chppService.matchDetails(matchId = request.matchId)
        } yield {
          import MatchDetailsExt.*
          matchDetails.toJson
        }

      case unknown => ZIO.fail(BadRequestError(s"Unknown tool: $unknown"))
    }

  private def parseArguments[T: JsonDecoder](call: FunctionCall): ZIO[Any, HattidError, T] =
    ZIO.fromEither(call.arguments.fromJson[T])
      .mapError(e => BadRequestError(s"Invalid arguments for ${call.name}: $e"))

  private def toolErrorMessage(error: HattidError): String = error match {
    case NotFoundError(_, _, description) => description
    case BadRequestError(description) => description
    case TeamNotFoundError(teamId) => s"Team $teamId not found"
    case NotValidAnswerFromOpenAI(description) => description
    case OpenAITimeoutError => "Request timed out"
    case _ => "Internal error while executing the tool"
  }
}
