package com.blackmorse.hattid.web.databases.requests.model.player

import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class SeriesPlayerStats(playerId: Long,
                             playerName: String,
                             teamId: Long,
                             teamName: String,
                             goals: Int,
                             rating: Int,
                             redCards: Int,
                             yellowCards: Int,
                             salary: Long)

object SeriesPlayerStats:
  given JsonEncoder[SeriesPlayerStats] = DeriveJsonEncoder.gen
