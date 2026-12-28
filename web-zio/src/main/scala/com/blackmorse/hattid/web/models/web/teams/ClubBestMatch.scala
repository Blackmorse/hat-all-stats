package com.blackmorse.hattid.web.models.web.teams

import com.blackmorse.hattid.web.databases.requests.model.`match`.TeamMatch
import com.blackmorse.hattid.web.models.web.matches.MatchLogos
import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class ClubBestMatch(category: String, value: Int, isCup: Boolean, matchDate: String, teamMatch: TeamMatch,
                         homeStars: Option[Double] = None, awayStars: Option[Double] = None,
                         logos: Option[MatchLogos] = None)

object ClubBestMatch:
  given JsonEncoder[ClubBestMatch] = DeriveJsonEncoder.gen[ClubBestMatch]
