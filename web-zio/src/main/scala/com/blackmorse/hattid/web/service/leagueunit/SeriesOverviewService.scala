package com.blackmorse.hattid.web.service.leagueunit

import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import com.blackmorse.hattid.web.databases.requests.matchdetails.SeriesRoundBestMatchesRequest
import com.blackmorse.hattid.web.databases.requests.model.player.SeriesPlayerStats
import com.blackmorse.hattid.web.databases.requests.playerstats.player.stats.SeriesPlayerStatsRequest
import com.blackmorse.hattid.web.models.web.leagueUnit.{SeriesOverview, SeriesPlayerRankings, SeriesRoundRankings}
import com.blackmorse.hattid.web.models.web.player.AvatarPart
import com.blackmorse.hattid.web.models.web.HattidError
import com.blackmorse.hattid.web.service.ChppService
import zio.ZIO

object SeriesOverviewService:
  private val previewSize = 16

  private def rankings(players: List[SeriesPlayerStats]): SeriesPlayerRankings =
    def ranked(value: SeriesPlayerStats => Long): List[SeriesPlayerStats] =
      players.filter(value(_) > 0)
        .sortBy(player => (value(player), player.playerId)).reverse
        .take(previewSize)

    val mostCarded = players.filter(player => player.redCards > 0 || player.yellowCards > 0)
      .sortBy(player => (player.redCards, player.yellowCards, player.playerId)).reverse
      .take(previewSize)

    SeriesPlayerRankings(ranked(_.goals), ranked(_.rating), mostCarded, ranked(_.salary))

  def overview(season: Int, series: OrderingKeyPath): ZIO[ClickhousePool & ChppService, HattidError, SeriesOverview] =
    val roundMatches = SeriesRoundBestMatchesRequest.execute(season, series).flatMap { matches =>
      val latestMatch = matches.maxByOption(_.teamMatch.round)
      ZIO.foreach(latestMatch.map(_.teamMatch.round)) { round =>
        SeriesPlayerStatsRequest.execute(season, series, Some(round))
          .map(players => SeriesRoundRankings(round, rankings(players)))
      }.map(latestRankings => (matches, latestMatch, latestRankings))
    }
    roundMatches
      .zipWithPar(SeriesPlayerStatsRequest.execute(season, series)) { case ((matches, latestMatch, latestRankings), players) =>
        val seasonRankings = rankings(players)
        SeriesOverview(
          roundMatch = latestMatch.filter(_.combinedHatstats > 0),
          topScorer = seasonRankings.topScorer.headOption,
          bestRated = seasonRankings.bestRated.headOption,
          mostCarded = seasonRankings.mostCarded.headOption,
          highestPaid = seasonRankings.highestPaid.headOption,
          seasonMatch = matches.headOption.filter(_.combinedHatstats > 0),
          seasonRankings = seasonRankings,
          latestRoundRankings = latestRankings
        )
      }
      .flatMap(withLeaderAvatars)

  private def withLeaderAvatars(overview: SeriesOverview): ZIO[ChppService, Nothing, SeriesOverview] =
    val leaders = List(overview.topScorer, overview.bestRated, overview.mostCarded, overview.highestPaid)
      .flatten.distinctBy(_.playerId)
    val byTeam = leaders.filter(player => player.teamId > 0 && player.teamId.isValidInt).groupBy(_.teamId)
    for
      chpp <- ZIO.service[ChppService]
      avatars <- ZIO.foreachPar(byTeam.toList) { (teamId, players) =>
        chpp.getTeamAvatars(teamId.toInt).orElseSucceed(Map.empty[Long, Seq[AvatarPart]]).map { roster =>
          players.flatMap(player => roster.get(player.playerId).map(player.playerId.toString -> _))
        }
      }
    yield overview.copy(avatars = avatars.flatten.toMap)
