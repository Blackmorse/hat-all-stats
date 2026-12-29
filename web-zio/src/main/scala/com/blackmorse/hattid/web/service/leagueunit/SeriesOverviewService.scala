package com.blackmorse.hattid.web.service.leagueunit

import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import com.blackmorse.hattid.web.databases.requests.matchdetails.SeriesRoundBestMatchesRequest
import com.blackmorse.hattid.web.databases.requests.model.player.SeriesPlayerStats
import com.blackmorse.hattid.web.databases.requests.playerstats.player.stats.SeriesPlayerStatsRequest
import com.blackmorse.hattid.web.models.web.leagueUnit.SeriesOverview
import com.blackmorse.hattid.web.models.web.player.AvatarPart
import com.blackmorse.hattid.web.models.web.HattidError
import com.blackmorse.hattid.web.service.ChppService
import zio.ZIO

object SeriesOverviewService:
  def overview(season: Int, series: OrderingKeyPath): ZIO[ClickhousePool & ChppService, HattidError, SeriesOverview] =
    SeriesRoundBestMatchesRequest.execute(season, series)
      .zipPar(SeriesPlayerStatsRequest.execute(season, series))
      .map { (matches, players) =>
        def leader(value: SeriesPlayerStats => Long): Option[SeriesPlayerStats] =
          players.maxByOption(player => (value(player), player.playerId)).filter(value(_) > 0)

        val mostCarded = players.maxByOption(player => (player.redCards, player.yellowCards, player.playerId))
          .filter(player => player.redCards > 0 || player.yellowCards > 0)

        SeriesOverview(
          roundMatch = matches.maxByOption(_.teamMatch.round).filter(_.combinedHatstats > 0),
          topScorer = leader(_.goals),
          bestRated = leader(_.rating),
          mostCarded = mostCarded,
          highestPaid = leader(_.salary),
          seasonMatch = matches.headOption.filter(_.combinedHatstats > 0)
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
