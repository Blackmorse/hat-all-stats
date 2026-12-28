package com.blackmorse.hattid.web

import com.blackmorse.hattid.web.routes.*
import com.blackmorse.hattid.web.zios.*
import com.blackmorse.hattid.web.databases.dao.InsertClickhouseDAO
import com.blackmorse.hattid.web.models.web.HattidError
import zio.*
import zio.http.*
import zio.http.codec.PathCodec.trailing

object ZIOWebServer extends ZIOAppDefault {

  private val routesSeq: Seq[Route[HattidEnv, HattidError]] =
    WorldRoutes.routes ++
      CommonRoutes.routes ++
      AnalyzerRoutes.routes ++
      DivisionLevelRoutes.routes ++
      LeagueRoutes.routes ++
      LeagueUnitRoutes.routes ++
      LoaderRoutes.routes ++
      MatchesRoutes.routes ++
      OverviewRoutes.routes ++
      PlayerRoutes.routes ++
      TeamRoutes.routes ++ 
      OauthRoutes.routes ++
      DonationsRoutes.routes ++
      OpenAIRoutes.routes

  private val unmatchedApi = Method.ANY / "api" / trailing ->
    handler { (_: Path, _: Request) => Response.notFound }

  private val loggedRoutes = (routesSeq :+ unmatchedApi).map { route =>
    // Use only the server's route template; even a path segment can contain a secret.
    val path = route.routePattern.pathCodec.render
    val logQuery = !path.startsWith("/api/oauth/") && route.routePattern != unmatchedApi.routePattern
    route
      .tapErrorZIO(e => ZIO.logError(e.toString))
      .handleError(_.toResponse)
      .transform[HattidEnv] { next =>
        Handler.fromFunctionZIO[Request] { request =>
          val params = if (logQuery) RequestLogQuery.safeParameters(request.url.queryParams) else Seq.empty
          InsertClickhouseDAO.requestLogZio(path, params)
            .catchAll(_ => ZIO.logWarning("Unable to write API request to ClickHouse"))
        } *> next
      }
  }

  val routes: Routes[HattidEnv, Nothing] = Routes(loggedRoutes.head, loggedRoutes.tail *)

  def run = for {
    args   <- getArgs
    envs   <- HattidEnv.env(args.head)
    t      <- Server.serve(routes)
//      .provide(Server.defaultWithPort(9000))
      .provideEnvironment(envs)
  } yield t
}
