package com.blackmorse.hattid.web.models.web.matches

import zio.json.{DeriveJsonCodec, JsonCodec}

case class MatchLogos(home: Option[String], away: Option[String])

object MatchLogos:
  given JsonCodec[MatchLogos] = DeriveJsonCodec.gen[MatchLogos]
