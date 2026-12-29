package com.blackmorse.hattid.web.models.web.leagueUnit

import com.blackmorse.hattid.web.databases.requests.model.`match`.SeriesRatedMatch
import com.blackmorse.hattid.web.databases.requests.model.player.SeriesPlayerStats
import com.blackmorse.hattid.web.models.web.player.AvatarPart
import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class SeriesOverview(roundMatch: Option[SeriesRatedMatch],
                          topScorer: Option[SeriesPlayerStats],
                          bestRated: Option[SeriesPlayerStats],
                          mostCarded: Option[SeriesPlayerStats],
                          highestPaid: Option[SeriesPlayerStats],
                          seasonMatch: Option[SeriesRatedMatch],
                          avatars: Map[String, Seq[AvatarPart]] = Map.empty)

object SeriesOverview:
  given JsonEncoder[SeriesOverview] = DeriveJsonEncoder.gen
