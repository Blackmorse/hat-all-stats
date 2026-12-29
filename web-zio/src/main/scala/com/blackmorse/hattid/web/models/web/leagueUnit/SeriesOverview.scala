package com.blackmorse.hattid.web.models.web.leagueUnit

import com.blackmorse.hattid.web.databases.requests.model.`match`.SeriesRatedMatch
import com.blackmorse.hattid.web.databases.requests.model.player.SeriesPlayerStats
import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class SeriesOverview(roundMatch: Option[SeriesRatedMatch],
                          topScorer: Option[SeriesPlayerStats],
                          bestRated: Option[SeriesPlayerStats],
                          mostCarded: Option[SeriesPlayerStats],
                          highestPaid: Option[SeriesPlayerStats],
                          seasonMatch: Option[SeriesRatedMatch])

object SeriesOverview:
  given JsonEncoder[SeriesOverview] = DeriveJsonEncoder.gen
