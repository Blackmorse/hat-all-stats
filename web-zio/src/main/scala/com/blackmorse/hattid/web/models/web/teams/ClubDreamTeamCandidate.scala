package com.blackmorse.hattid.web.models.web.teams

import com.blackmorse.hattid.web.databases.requests.model.player.DreamTeamPlayer
import com.blackmorse.hattid.web.models.web.player.AvatarPart
import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class ClubDreamTeamCandidate(player: DreamTeamPlayer, category: String, value: Long, avatar: Seq[AvatarPart] = Seq.empty)

object ClubDreamTeamCandidate:
  given JsonEncoder[ClubDreamTeamCandidate] = DeriveJsonEncoder.gen[ClubDreamTeamCandidate]
