package com.blackmorse.hattid.web.models.web.teams

import com.blackmorse.hattid.web.models.web.player.AvatarPart
import zio.json.{DeriveJsonEncoder, JsonEncoder}

enum ClubDreamTeamType(val param: String):
  case Performers extends ClubDreamTeamType("performers")
  case GoalMachines extends ClubDreamTeamType("goalMachines")
  case Legends extends ClubDreamTeamType("legends")

case class ClubDreamTeamPlayerKey(playerId: Long, firstName: String, lastName: String, nationality: Int)
object ClubDreamTeamPlayerKey:
  given JsonEncoder[ClubDreamTeamPlayerKey] = DeriveJsonEncoder.gen[ClubDreamTeamPlayerKey]

case class ClubDreamTeamPlayer(playerSortingKey: ClubDreamTeamPlayerKey, role: String, rating: Int)
object ClubDreamTeamPlayer:
  given JsonEncoder[ClubDreamTeamPlayer] = DeriveJsonEncoder.gen[ClubDreamTeamPlayer]

case class ClubDreamTeamCandidate(player: ClubDreamTeamPlayer, value: Long, avatar: Seq[AvatarPart] = Seq.empty)

object ClubDreamTeamCandidate:
  given JsonEncoder[ClubDreamTeamCandidate] = DeriveJsonEncoder.gen[ClubDreamTeamCandidate]
