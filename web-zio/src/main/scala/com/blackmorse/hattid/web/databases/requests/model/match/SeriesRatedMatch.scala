package com.blackmorse.hattid.web.databases.requests.model.`match`

import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class SeriesRatedMatch(combinedHatstats: Int, matchDate: String, teamMatch: TeamMatch)

object SeriesRatedMatch:
  given JsonEncoder[SeriesRatedMatch] = DeriveJsonEncoder.gen
