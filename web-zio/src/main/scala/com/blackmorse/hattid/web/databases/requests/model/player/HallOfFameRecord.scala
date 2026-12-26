package com.blackmorse.hattid.web.databases.requests.model.player

case class HallOfFameRecord(category: String, playerId: Long, value: Long, matchId: Option[Long],
                            matchDate: Option[String], position: Option[String])
