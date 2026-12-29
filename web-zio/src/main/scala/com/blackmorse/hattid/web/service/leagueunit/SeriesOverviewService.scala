package com.blackmorse.hattid.web.service.leagueunit

import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import com.blackmorse.hattid.web.databases.requests.matchdetails.SeriesRoundBestMatchesRequest
import com.blackmorse.hattid.web.databases.requests.model.player.SeriesPlayerStats
import com.blackmorse.hattid.web.databases.requests.playerstats.player.stats.SeriesPlayerStatsRequest
import com.blackmorse.hattid.web.models.web.leagueUnit.SeriesOverview

object SeriesOverviewService:
  def overview(season: Int, series: OrderingKeyPath): DBIO[SeriesOverview] =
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
