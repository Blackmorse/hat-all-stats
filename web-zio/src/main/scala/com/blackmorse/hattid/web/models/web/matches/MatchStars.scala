package com.blackmorse.hattid.web.models.web.matches

import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class MatchStars(home: Option[Double], away: Option[Double], logos: Option[MatchLogos] = None)

object MatchStars:
  given JsonEncoder[MatchStars] = DeriveJsonEncoder.gen[MatchStars]
