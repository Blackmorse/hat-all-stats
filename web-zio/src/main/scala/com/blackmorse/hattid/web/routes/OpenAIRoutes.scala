package com.blackmorse.hattid.web.routes

import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.oauthtokens.OauthTokensRequest
import com.blackmorse.hattid.web.models.clickhouse.OauthTokenCh
import com.blackmorse.hattid.web.models.web.{BadRequestError, HattidError, OauthRequestTokenDoesntExist, OpenAITimeoutError, UserContext}
import com.blackmorse.hattid.web.oauth.OauthCache
import com.blackmorse.hattid.web.openai.*
import com.blackmorse.hattid.web.openai.OpenAIResponseHandler.ToolEnv
import com.blackmorse.hattid.web.openai.models.ChatRequest
import com.blackmorse.hattid.web.service.ChppService
import com.blackmorse.hattid.web.webclients.AccessConfig
import com.blackmorse.hattid.web.zios.*
import zio.http.*
import zio.json.*
import zio.stream.ZStream
import zio.{IO, ZIO, durationInt}

object OpenAIRoutes {
  private val openAIKeyHeader = "OpenAI-Key"

  // Bounds a whole answer, including all tool rounds
  private val answerTimeout = 5.minutes
  private val pingInterval = 15.seconds

  val routes: Seq[Route[Client & OpenAI & ClickhousePool & ChppService & OauthCache.CacheType, HattidError]] = Seq(
    Method.GET / "api" / "chatbot" / "models" -> handler { (req: Request) =>
      for {
        _         <- userContext(req)
        openaiKey <- openAIKey(req)
        openAI    <- ZIO.service[OpenAI]
        models    <- openAI.models(openaiKey)
      } yield Response.json(models.toJson)
    },
    // Validation errors are returned as regular HTTP errors. Once the validation passes,
    // the answer is streamed as server-sent events (see ChatEvent), and later errors arrive as an "error" event
    Method.POST / "api" / "chatbot" / "ask" -> handler { (req: Request) =>
      for {
        userContext <- userContext(req)
        openaiKey   <- openAIKey(req)
        teamId      <- req.longParam("teamId")
        body        <- req.body.asString.mapError(_ => BadRequestError("Unable to read body"))
        chatRequest <- ZIO.fromEither(body.fromJson[ChatRequest]).mapError(e => BadRequestError(s"Invalid request body: $e"))
        model       <- ZIO.fromEither(chatRequest.validModel).mapError(BadRequestError(_))
        history     <- ZIO.fromEither(chatRequest.toInput).mapError(BadRequestError(_))
        // The user's teams come from OauthCache, so the ownership check doesn't call CHPP on every question
        team        <- ZIO.fromOption(userContext.teams.find(_.teamId == teamId))
                         .orElseFail(BadRequestError("Team doesn't belong to the user"))
        oauthToken  <- accessToken(req)
        context = ChatContext(
          accessConfig = AccessConfig(oauthToken.accessToken, oauthToken.accessTokenSecret),
          openaiKey = openaiKey,
          model = model,
          teamId = team.teamId,
          teamName = team.teamName)
        env <- ZIO.environment[ToolEnv]
      } yield {
        val answer = OpenAIResponseHandler.stream(history, context)
          .interruptWhen(ZIO.sleep(answerTimeout) *> ZIO.fail(OpenAITimeoutError))
          .catchAll(error =>
            ZStream.fromZIO(ZIO.logWarning(s"Chat answer failed: $error").as(ChatEvent.fromError(error))))

        val events = answer
          .merge(ZStream.tick(pingInterval).drop(1).as(ChatEvent.Ping), ZStream.HaltStrategy.Left)
          .map(ChatEvent.toServerSentEvent)
          .provideEnvironment(env)

        Response.fromServerSentEvents(events)
          .addHeader(Header.CacheControl.NoCache)
          // Disables nginx response buffering, otherwise the events reach the browser only at the end
          .addHeader("X-Accel-Buffering", "no")
      }
    }
  )

  // Validates the session and returns the user with their teams, cached for an hour by OauthCache
  private def userContext(req: Request): ZIO[OauthCache.CacheType, HattidError, UserContext] =
    for {
      requestToken <- req.sessionToken
      oauthCache   <- ZIO.service[OauthCache.CacheType]
      userContext  <- oauthCache.get(requestToken)
    } yield userContext

  // The user's CHPP access token, needed for private data such as the player list
  private def accessToken(req: Request): ZIO[ClickhousePool, HattidError, OauthTokenCh] =
    for {
      requestToken <- req.sessionToken
      oauthToken   <- OauthTokensRequest.execute(requestToken).someOrFail(OauthRequestTokenDoesntExist)
    } yield oauthToken

  private def openAIKey(req: Request): IO[HattidError, String] =
    ZIO.fromOption(req.headers.get(openAIKeyHeader).map(_.trim).filter(_.nonEmpty))
      .orElseFail(BadRequestError(s"Missing $openAIKeyHeader header"))
}
