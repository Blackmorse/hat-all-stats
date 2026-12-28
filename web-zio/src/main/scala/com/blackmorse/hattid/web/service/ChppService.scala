package com.blackmorse.hattid.web.service

import chpp.avatars.AvatarRequest
import chpp.avatars.models.AvatarContainer
import chpp.commonmodels.MatchType
import chpp.leaguedetails.LeagueDetailsRequest
import chpp.leaguedetails.models.LeagueDetails
import chpp.leaguefixtures.LeagueFixturesRequest
import chpp.leaguefixtures.models.LeagueFixtures
import chpp.managercompendium.ManagerCompendiumRequest
import chpp.managercompendium.models.ManagerCompendium
import chpp.matchdetails.MatchDetailsRequest
import chpp.matchdetails.models.MatchDetails
import chpp.matchlineup.MatchLineupRequest
import chpp.matchlineup.models.MatchLineup
import chpp.matches.MatchesRequest
import chpp.matches.models.Matches
import chpp.matchesarchive.MatchesArchiveRequest
import chpp.matchesarchive.models.MatchesArchive
import chpp.playerdetails.PlayerDetailsRequest
import chpp.playerdetails.models.PlayerDetails
import chpp.players.PlayersRequest
import chpp.players.models.Players
import chpp.search.SearchRequest
import chpp.search.models.Search
import chpp.teamdetails.TeamDetailsRequest
import chpp.teamdetails.models.{Team, TeamDetails}
import chpp.translations.TranslationsRequest
import chpp.translations.models.Translations
import chpp.worlddetails.WorldDetailsRequest
import chpp.worlddetails.models.{League, WorldDetails}
import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.model.player.DreamTeamPlayer
import com.blackmorse.hattid.web.databases.requests.teamrankings.HistoryTeamLeagueUnitInfoRequest
import com.blackmorse.hattid.web.models.clickhouse.NearestMatch
import com.blackmorse.hattid.web.models.web.matches.{MatchLogos, MatchStars, SingleMatch}
import com.blackmorse.hattid.web.models.web.player.AvatarPart
import com.blackmorse.hattid.web.models.web.{BadGatewayError, BadRequestError, HattidError, NotFoundError, TeamNotFoundError}
import com.blackmorse.hattid.web.service.leagueinfo.LeagueInfoServiceZIO
import com.blackmorse.hattid.web.webclients.{AccessConfig, AuthConfig, ChppClient}
import zio.{Duration, IO, Semaphore, ZIO, ZLayer}
import zio.cache.{Cache, Lookup}
import zio.http.Client
import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class NearestMatches(playedMatches: Seq[NearestMatch], upcomingMatches: Seq[NearestMatch])

object NearestMatches {
  implicit val jsonEncoder: JsonEncoder[NearestMatches] = DeriveJsonEncoder.gen[NearestMatches]
}

object ChppService {
  private type RosterAvatars = Map[Long, Seq[AvatarPart]]
  private case class LineupKey(matchId: Long, teamId: Long)

  def make: ZLayer[ChppClient, Nothing, ChppService] = ZLayer {
    for {
      chppClient <- ZIO.service[ChppClient]
      avatarRequests <- Semaphore.make(6)
      avatars <- Cache.makeWith(
        capacity = 2048,
        lookup = Lookup((teamId: Int) => avatarRequests.withPermit(fetchTeamAvatars(chppClient, teamId))
          .timeoutFail(BadGatewayError(s"Avatar lookup for team $teamId timed out"))(Duration.fromSeconds(5)))
      )(exit => if (exit.isSuccess) Duration.fromSeconds(900) else Duration.fromSeconds(30))
      lineupRequests <- Semaphore.make(8)
      lineupStars <- Cache.makeWith(
        capacity = 4096,
        lookup = Lookup((key: LineupKey) => lineupRequests.withPermit(fetchLineupStars(chppClient, key))
          .timeoutFail(BadGatewayError(s"Lineup lookup for match ${key.matchId} timed out"))(Duration.fromSeconds(5)))
      )(exit => exit match
        case zio.Exit.Success(Some(_)) => Duration.fromSeconds(43200)
        case _ => Duration.fromSeconds(30)
      )
    } yield new ChppService(chppClient, avatars, lineupStars)
  }

  private def fetchLineupStars(chppClient: ChppClient, key: LineupKey): IO[HattidError, Option[Double]] =
    chppClient.executeZio[MatchLineup, MatchLineupRequest](MatchLineupRequest(
      matchId = Some(key.matchId), teamId = Some(key.teamId)
    )).map { lineup =>
      Option.when(lineup.team.teamId == key.teamId)(lineup.team.lineup)
        .flatMap { players =>
          val starsByPlayer = players.flatMap { player =>
            player.ratingStars.filter(_ > 0).map(player.playerId -> _)
          }.groupMapReduce(_._1)(_._2)(math.max)
          Option.when(starsByPlayer.nonEmpty)(starsByPlayer.values.sum)
        }
    }.tapError(error => ZIO.logWarning(s"CHPP lineup lookup for match ${key.matchId}, team ${key.teamId} failed: $error"))

  private def fetchTeamAvatars(chppClient: ChppClient, teamId: Int): IO[HattidError, RosterAvatars] =
    chppClient.executeZio[AvatarContainer, AvatarRequest](AvatarRequest(teamId = Some(teamId)))
      .map(_.team.players.iterator.map { player =>
        val parts = Seq(AvatarPart(player.backgroundUrl, 0, 0)) ++
          player.layers.map(layer => AvatarPart(layer.image, layer.x, layer.y))
        player.playerId -> parts
      }.toMap)
}

class ChppService private (chppClient: ChppClient,
                          avatars: Cache[Int, HattidError, ChppService.RosterAvatars],
                          lineupStars: Cache[ChppService.LineupKey, HattidError, Option[Double]]) {

  private def withClient[R, E, A](f: (chppClient: ChppClient) => ZIO[R, E, A]): ZIO[R & ChppClient, E, A] =
    ZIO.serviceWithZIO[ChppClient](f)

  def getTeamById(teamId: Long): ZIO[Any, HattidError, (Team, TeamDetails)] =
    chppClient.executeZio[TeamDetails, TeamDetailsRequest](TeamDetailsRequest(teamId = Some(teamId)))
      .flatMap { teamDetails =>
        findTeamId(teamDetails, teamId) match {
          case Left(notFoundError) => ZIO.fail(notFoundError)
          case Right(team) => ZIO.succeed((team, teamDetails))
        }
  }

  def getTeamsSimple(teamId: Long): ZIO[Any, HattidError, TeamDetails] =
      chppClient.executeZio[TeamDetails, TeamDetailsRequest](TeamDetailsRequest(teamId = Some(teamId)))

  def getTeamLogo(teamId: Long): IO[HattidError, Option[String]] =
    getTeamsSimple(teamId).map(_.teams.find(_.teamId == teamId).flatMap(_.logoUrl))

  def optionalTeamLogo(teamId: Long): ZIO[Any, Nothing, Option[String]] =
    if (teamId <= 0) ZIO.none
    else getTeamLogo(teamId).orElseSucceed(None)
      .timeout(Duration.fromSeconds(5)).map(_.flatten)

  def matchLogos(homeTeamId: Long, awayTeamId: Long): ZIO[Any, Nothing, MatchLogos] =
    if (homeTeamId == awayTeamId) optionalTeamLogo(homeTeamId).map(logo => MatchLogos(logo, logo))
    else optionalTeamLogo(homeTeamId).zipWithPar(optionalTeamLogo(awayTeamId))(MatchLogos.apply)

  def withMatchLogos(matc: SingleMatch): ZIO[Any, Nothing, SingleMatch] =
    matchLogos(matc.homeTeamId, matc.awayTeamId).map(logos => matc.copy(logos = Some(logos)))

  def playerDetails(playerId: Long): ZIO[Any, HattidError, PlayerDetails] =
    fetchPlayerDetails(playerId)
      .mapError {
        case BadRequestError(_) => NotFoundError(
          entityType = "PLAYER",
          entityId = playerId.toString,
          description = s"Player not found, error from CHPP")
        case e => e

  }

  def fetchPlayerDetails(playerId: Long): ZIO[Any, HattidError, PlayerDetails] =
    chppClient.executeZio[PlayerDetails, PlayerDetailsRequest](PlayerDetailsRequest(playerId = playerId))

  def matchStars(matchId: Long, homeTeamId: Long, awayTeamId: Long): ZIO[Any, Nothing, MatchStars] =
    lineupStars.get(ChppService.LineupKey(matchId, homeTeamId)).orElseSucceed(None)
      .zipWithPar(lineupStars.get(ChppService.LineupKey(matchId, awayTeamId)).orElseSucceed(None)) {
        (home, away) => MatchStars(home, away)
      }

  private def findTeamId(teamDetails: TeamDetails, teamId: Long): Either[TeamNotFoundError, Team] = {
    val teamOpt = teamDetails.teams
      .find(_.teamId == teamId)
      .filter(_ => teamDetails.user.userId != 0L && teamDetails.user.userId != 13537902L)
    teamOpt match {
      case None => Left(TeamNotFoundError(teamId))
      case Some(team) => Right(team)
    }
  }
  
  def leagueDetails(leagueUnitId: Int): ZIO[Any, HattidError, LeagueDetails] =
    chppClient.executeZio[LeagueDetails, LeagueDetailsRequest](LeagueDetailsRequest(leagueUnitId = Some(leagueUnitId)))
      .mapError {
        // Map CHPP errors to our errors
        case BadRequestError(error) => NotFoundError( 
          entityType = "LEAGUE_UNIT",
          entityId = leagueUnitId.toString,
          description = s"League unit not found, error from CHPP: $error")
        case e => e

  }
  
  def getWorldDetails(): ZIO[Any, HattidError, WorldDetails] =
    chppClient.executeZio[WorldDetails, WorldDetailsRequest](WorldDetailsRequest())

  def getDivisionLevelAndLeagueUnit(team: Team, season: Int): ZIO[ClickhousePool & LeagueInfoServiceZIO, HattidError, (Int, Long)] = {
    for {
      league     <- chppClient.executeZio[WorldDetails, WorldDetailsRequest](WorldDetailsRequest(leagueId = Some(team.league.leagueId)))
        .map(_.leagueList.head)
      result     <- getDivisionLevelFromChppOrCh(league, team, season)
    } yield result
  }

  private def getDivisionLevelFromChppOrCh(league: League, team: Team, season: Int): ZIO[ClickhousePool & LeagueInfoServiceZIO, HattidError, (Int, Long)] = {
    val htRound = league.matchRound
    
    val currentSeasonZIO = for {
      leagueInfoService <- ZIO.service[LeagueInfoServiceZIO]
      currentSeason     <- leagueInfoService.currentSeason(team.league.leagueId)
    } yield currentSeason

    currentSeasonZIO.flatMap { currentSeason =>
      if (htRound == 16
        || currentSeason > season
        || league.season - league.seasonOffset > season) {

        HistoryTeamLeagueUnitInfoRequest.execute(season, team.league.leagueId, team.teamId)
          .map(infoOpt => {
            infoOpt.map(info => (info.divisionLevel, info.leagueUnitId))
              .getOrElse((team.leagueLevelUnit.leagueLevel, team.leagueLevelUnit.leagueLevelUnitId))
          })
      } else {
        ZIO.succeed((team.leagueLevelUnit.leagueLevel, team.leagueLevelUnit.leagueLevelUnitId.toLong))
      }
    }
  }
  
  def nearestMatches(teamId: Long): ZIO[Any, HattidError, NearestMatches] = {
    for {
      response   <- chppClient.executeZio[Matches, MatchesRequest](MatchesRequest(teamId = Some(teamId)))
    } yield {
      val matches = response.team.matchList
        .filter(_.matchType == MatchType.LEAGUE_MATCH)
        .map(NearestMatch.chppMatchToNearestMatch)

      val playedMatches = matches
        .filter(_.status == "FINISHED")
        .sortBy(_.matchDate)
        .takeRight(3)

      val upcomingMatches = matches.filter(_.status == "UPCOMING")
        .sortBy(_.matchDate)
        .take(3)
      NearestMatches(playedMatches, upcomingMatches)
    }
  }
  
  def matches(teamId: Long): ZIO[Any, HattidError, Matches] =
    chppClient.executeZio[Matches, MatchesRequest](MatchesRequest(teamId = Some(teamId)))

  def matchesArchive(teamId: Long): ZIO[Any, HattidError, MatchesArchive] =
    chppClient.executeZio[MatchesArchive, MatchesArchiveRequest](MatchesArchiveRequest(teamId = Some(teamId)))

  def currentTeamPlayedMatchesAndUpcomingOpponents(teamId: Long): ZIO[Any, HattidError, (Seq[NearestMatch], Seq[(Long, String)])] =
    chppClient.executeZio[Matches, MatchesRequest](MatchesRequest(teamId = Some(teamId)))
      .map(matches => {
        val currentTeamPlayedMatches = matches.team.matchList
          .filter(m => m.matchType == MatchType.LEAGUE_MATCH || m.matchType == MatchType.CUP_MATCH)
          .filter(_.status == "FINISHED")
          .sortBy(_.matchDate)
          .takeRight(3)
          .map(NearestMatch.chppMatchToNearestMatch)

        val currentTeamNextOpponents = matches.team.matchList
          .filter(m => m.matchType == MatchType.LEAGUE_MATCH || m.matchType == MatchType.CUP_MATCH)
          .filter(_.status == "UPCOMING")
          .sortBy(_.matchDate)
          .take(3)
          .map(matc => {
            if (matc.homeTeam.homeTeamId == teamId) {
              (matc.awayTeam.awayTeamId, matc.awayTeam.awayTeamName)
            } else {
              (matc.homeTeam.homeTeamId, matc.homeTeam.homeTeamName)
            }
          })

        (currentTeamPlayedMatches, currentTeamNextOpponents)
      })


  def matchDetails(matchId: Long): ZIO[Any, HattidError, MatchDetails] =
    chppClient.executeZio[MatchDetails, MatchDetailsRequest](MatchDetailsRequest(matchId = Some(matchId)))
      .mapError {
        case BadRequestError(error) => NotFoundError(
          entityType = "MATCH",
          entityId = matchId.toString,
          description = s"Match not found, error from CHPP: $error")
        case e => e
      }


  def getPlayerAvatar(teamId: Int, playerId: Long): ZIO[Any, HattidError, Seq[AvatarPart]] =
    getTeamAvatars(teamId).map(_.getOrElse(playerId, Seq.empty))

  def getTeamAvatars(teamId: Int): ZIO[Any, HattidError, Map[Long, Seq[AvatarPart]]] =
    avatars.get(teamId)

  def withDreamTeamAvatars(players: List[DreamTeamPlayer]): IO[Nothing, List[DreamTeamPlayer]] = {
    val teams = players.map(_.playerSortingKey.teamId).distinct.filter(id => id > 0 && id.isValidInt)
    ZIO.foreachPar(teams) { teamId =>
      getTeamAvatars(teamId.toInt).orElseSucceed(Map.empty[Long, Seq[AvatarPart]]).map(teamId -> _)
    }.map { rosters =>
      val byTeam = rosters.toMap
      players.map { player =>
        val key = player.playerSortingKey
        player.copy(avatar = byTeam.get(key.teamId).flatMap(_.get(key.playerId)).getOrElse(Seq.empty))
      }
    }
  }

  
  def search(searchRequest: SearchRequest): ZIO[Any, HattidError, Search] =
    chppClient.executeZio[Search, SearchRequest](searchRequest)
  
  def leagueFixtures(leagueUnitId: Int, offsettedSeason: Int): ZIO[Any, HattidError, LeagueFixtures] =
    chppClient.executeZio[LeagueFixtures, LeagueFixturesRequest](LeagueFixturesRequest(leagueLevelUnitId = Some(leagueUnitId), season = Some(offsettedSeason)))
  
  def translations(languageId: Int): ZIO[Any, HattidError, Translations] =
    chppClient.executeZio[Translations, TranslationsRequest](TranslationsRequest(languageId = languageId))
    
  def managerCompendium(accessConfig: AccessConfig): IO[HattidError, ManagerCompendium] =
    chppClient.executeZio[ManagerCompendium, ManagerCompendiumRequest](ManagerCompendiumRequest(), Some(accessConfig))

  def players(accessConfig: AccessConfig, teamId: Long): IO[HattidError, Players] =
    chppClient.executeZio[Players, PlayersRequest](PlayersRequest(teamId = Some(teamId), includeMatchInfo = Some(false)), Some(accessConfig))
}
