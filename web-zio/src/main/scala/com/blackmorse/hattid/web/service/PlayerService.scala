package com.blackmorse.hattid.web.service

import chpp.commonmodels.MatchType
import chpp.playerdetails.models.Player
import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.model.player.{PlayerHistory, PlayerSnapshot}
import com.blackmorse.hattid.web.databases.requests.playerstats.player.{LatestPlayerSnapshotsRequest, PlayerHistoryRequest}
import com.blackmorse.hattid.web.models.web.{HattidError, NotFoundError}
import com.blackmorse.hattid.web.models.web.player.*
import com.blackmorse.hattid.web.service.leagueinfo.{Finished, LeagueInfoServiceZIO, LeagueState, LoadingInfo}
import com.blackmorse.hattid.web.utils.{CurrencyUtils, Romans}
import zio.*

import scala.collection.mutable

object PlayerService {
  private case class Club(leagueId: Int, divisionLevel: Int, seriesId: Int, seriesName: String, id: Long, name: String)

  private def profile(playerId: Long): ZIO[ChppService & ClickhousePool, HattidError, Either[PlayerSnapshot, Player]] = {
    def archived(error: NotFoundError) =
      LatestPlayerSnapshotsRequest.execute(List(playerId)).flatMap { snapshots =>
        ZIO.fromOption(snapshots.headOption).orElseFail(error).map(Left(_))
      }

    ZIO.serviceWithZIO[ChppService](_.fetchPlayerDetails(playerId)).foldZIO(
      {
        case error: NotFoundError if error.entityType == NotFoundError.PLAYER => archived(error)
        case error => ZIO.fail(error)
      },
      details => {
        val player = details.player
        if (player.owningTeam.teamId > 0) ZIO.succeed(Right(player))
        else archived(NotFoundError(NotFoundError.PLAYER, playerId.toString, "Player has no active club"))
      }
    )
  }

  def details(playerId: Long): ZIO[ChppService & ClickhousePool, HattidError, RestPlayerDetails] =
    for {
      source <- profile(playerId)
      history <- PlayerHistoryRequest.execute(playerId)
      details <- source match {
        case Left(snapshot) =>
          val characteristics = CurrentPlayerCharacteristics(
            playerPosition(history), snapshot.salary, snapshot.tsi, snapshot.age,
            None, snapshot.injuryLevel, None, None, None
          )
          ZIO.succeed(detailsFromHistory(playerId, snapshot.firstName, snapshot.lastName, characteristics,
            snapshot.nationality, Seq.empty, history, Some(snapshot.observedOn)))
        case Right(player) =>
          val characteristics = CurrentPlayerCharacteristics(
            playerPosition(history), player.salary, player.tsi, player.age * 112 + player.ageDays,
            Some(player.playerForm), player.injuryLevel, Some(player.experience), Some(player.leaderShip), Some(player.specialty)
          )
          ZIO.serviceWithZIO[ChppService](_.getPlayerAvatar(player.owningTeam.teamId.toInt, playerId)).map { avatar =>
            detailsFromHistory(playerId, player.firstName, player.lastName, characteristics,
              player.nativeLeagueId, avatar, history, None)
          }
      }
    } yield details

  private def detailsFromHistory(playerId: Long, firstName: String, lastName: String,
                                 characteristics: CurrentPlayerCharacteristics, nationality: Int,
                                 avatar: Seq[AvatarPart], history: List[PlayerHistory], lastRecordedOn: Option[String]): RestPlayerDetails =
    RestPlayerDetails(playerId, firstName, lastName, characteristics, nationality, playerLeagueUnitHistory(history),
      avatar, playerSeasonStats(history), playerCharts(history), lastRecordedOn)

  def levelData(playerId: Long): ZIO[ChppService & ClickhousePool & LeagueInfoServiceZIO & TranslationsService, HattidError, RestPlayerData] =
    for {
      source <- profile(playerId)
      leagueInfo <- ZIO.service[LeagueInfoServiceZIO]
      data <- source match {
        case Left(snapshot) =>
          val club = Club(snapshot.leagueId, snapshot.divisionLevel, snapshot.leagueUnitId, snapshot.leagueUnitName,
            snapshot.teamId, snapshot.teamName)
          leagueInfo.leagueState(club.leagueId).option.flatMap { state =>
            makeLevelData(playerId, snapshot.firstName, snapshot.lastName, club, state,
              List(snapshot.season -> List(snapshot.round)))
          }
        case Right(player) =>
          val team = player.owningTeam
          for {
            state <- leagueInfo.leagueState(team.leagueId)
            (club, _) <- ZIO.serviceWithZIO[ChppService](_.getTeamById(team.teamId))
            series = club.leagueLevelUnit
            data <- makeLevelData(playerId, player.firstName, player.lastName,
              Club(team.leagueId, series.leagueLevel, series.leagueLevelUnitId, series.leagueLevelUnitName,
                team.teamId, team.teamName), Some(state), Nil)
          } yield data
      }
    } yield data

  private def makeLevelData(playerId: Long, firstName: String, lastName: String, club: Club, state: Option[LeagueState],
                            archivedRounds: List[(Int, List[Int])]): ZIO[LeagueInfoServiceZIO & TranslationsService, Nothing, RestPlayerData] =
    for {
      translations <- ZIO.service[TranslationsService]
      countries <- state match {
        case Some(league) => ZIO.succeed(league.idToCountryName)
        case None => ZIO.serviceWithZIO[LeagueInfoServiceZIO](_.idToStringCountryMap)
      }
      country = state.flatMap(_.league.country)
    } yield RestPlayerData(
      playerId = playerId,
      firstName = firstName,
      lastName = lastName,
      leagueId = club.leagueId,
      leagueName = state.map(_.league.englishName).getOrElse(""),
      divisionLevel = club.divisionLevel,
      divisionLevelName = if (club.divisionLevel > 0) Romans(club.divisionLevel) else "",
      leagueUnitId = club.seriesId,
      leagueUnitName = club.seriesName,
      teamId = club.id,
      teamName = club.name,
      seasonOffset = state.fold(0)(_.league.seasonOffset),
      seasonRoundInfo = state.map(_.seasonRoundInfo).filter(_.nonEmpty).getOrElse(archivedRounds),
      currency = CurrencyUtils.currencyName(country),
      currencyRate = CurrencyUtils.currencyRate(country),
      countries = countries,
      loadingInfo = state.fold[LoadingInfo](Finished)(_.loadingInfo),
      translations = translations.translations
    )

  private def playerCharts(history: List[PlayerHistory]): List[PlayerChartEntry] = {
    history.sortBy(h => (h.season, h.round, h.age))
      .map(playerHistory =>
        PlayerChartEntry(age = playerHistory.age,
          salary = playerHistory.salary,
          tsi = playerHistory.tsi,
          rating = playerHistory.rating,
          ratingEndOfMatch = playerHistory.ratingEndOfMatch
        )
      )
  }

  private def playerPosition(history: List[PlayerHistory]): String = {
    val sortedHistory = history.sortBy(h => (h.season, h.round)).reverse
    sortedHistory.headOption.map(_.playerSortingKey.teamId)
      .flatMap(lastTeamId =>
        sortedHistory
          .filter(_.role != "none")
          .takeWhile(_.playerSortingKey.teamId == lastTeamId)
          .take(10)
          .map(_.role)
          .groupBy(identity)
          .map{case (role, list) => (role, list.size)}
          .toList
          .sortBy(_._2)
          .reverse
          .headOption
          .map(_._1))
      .getOrElse("")
  }

  private def playerSeasonStats(history: List[PlayerHistory]): PlayerSeasonStats = {
    val entries = history.groupBy(_.season).map{case (season, histories) =>
      val leagueGoals = histories.filter(_.matchType == MatchType.LEAGUE_MATCH).map(_.goals).sum
      val cupGoals = histories.filter(_.matchType != MatchType.LEAGUE_MATCH).map(_.goals).sum
      PlayerSeasonStatsEntry(
        season = season,
        leagueGoals = leagueGoals,
        cupGoals = cupGoals,
        allGoals = leagueGoals + cupGoals,
        yellowCards = histories.map(_.yellowCards).sum,
        redCards = histories.map(_.redCards).sum,
        matches = histories.size,
        playedMinutes = histories.map(_.playedMinutes).sum
      )
    }.toList.sortBy(_.season)

    PlayerSeasonStats(
      entries = entries,
      totalLeagueGoals = entries.map(_.leagueGoals).sum,
      totalCupGoals = entries.map(_.cupGoals).sum,
      totalAllGoals = entries.map(_.allGoals).sum,
      totalYellowCards = entries.map(_.yellowCards).sum,
      totalRedCard = entries.map(_.redCards).sum,
      totalMatches = entries.map(_.matches).sum,
      totalPlayedMinutes = entries.map(_.playedMinutes).sum
    )
  }

  private def playerLeagueUnitHistory(history: List[PlayerHistory]): List[PlayerLeagueUnitEntry] = {
    val sortedHistory = history.sortBy(h => (h.season, h.round, h.age))

    val result = mutable.Buffer[PlayerLeagueUnitEntry]()

    for (i <- sortedHistory.indices) {
      if (i != 0 &&
        sortedHistory(i).playerSortingKey.teamId != sortedHistory(i - 1).playerSortingKey.teamId) {
        result.append(PlayerLeagueUnitEntry(
          season = sortedHistory(i).season,
          round = sortedHistory(i).round,
          fromLeagueId = sortedHistory(i - 1).playerSortingKey.leagueId,
          fromLeagueUnitId = sortedHistory(i - 1).playerSortingKey.leagueUnitId.toInt,
          fromLeagueUnitName = sortedHistory(i - 1).playerSortingKey.leagueUnitName,
          fromTeamId = sortedHistory(i - 1).playerSortingKey.teamId,
          fromTeamName = sortedHistory(i - 1).playerSortingKey.teamName,
          toLeagueId = sortedHistory(i).playerSortingKey.leagueId,
          toLeagueUnitId = sortedHistory(i).playerSortingKey.leagueUnitId.toInt,
          toLeagueUnitName = sortedHistory(i).playerSortingKey.leagueUnitName,
          toTeamId = sortedHistory(i).playerSortingKey.teamId,
          toTeamName = sortedHistory(i).playerSortingKey.teamName,
          tsi = sortedHistory(i - 1).tsi,
          salary = sortedHistory(i - 1).salary,
          age = sortedHistory(i).age
        ))
      }
    }

    result.toList.reverse
  }
}
