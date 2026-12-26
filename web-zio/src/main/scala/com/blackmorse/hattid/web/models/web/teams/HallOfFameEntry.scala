package com.blackmorse.hattid.web.models.web.teams

import com.blackmorse.hattid.web.models.web.player.AvatarPart
import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class HallOfFameEntry(category: String, value: Long, matchId: Option[Long], matchDate: Option[String],
                           position: Option[String], player: HallOfFamePlayer)

object HallOfFameEntry:
  given JsonEncoder[HallOfFameEntry] = DeriveJsonEncoder.gen[HallOfFameEntry]

case class HallOfFamePlayer(playerId: Long, firstName: String, lastName: String, age: Int,
                            teamId: Long, teamName: String, nationality: Int, avatar: Seq[AvatarPart],
                            status: HallOfFamePlayerStatus, observedOn: Option[String])

object HallOfFamePlayer:
  given JsonEncoder[HallOfFamePlayer] = DeriveJsonEncoder.gen[HallOfFamePlayer]

enum HallOfFamePlayerStatus:
  case Active, Inactive, Unavailable

object HallOfFamePlayerStatus:
  given JsonEncoder[HallOfFamePlayerStatus] = JsonEncoder.string.contramap(_.toString)
