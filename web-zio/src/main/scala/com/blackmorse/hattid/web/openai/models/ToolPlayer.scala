package com.blackmorse.hattid.web.openai.models

import chpp.players.models.Player
import zio.json.JsonEncoder

object ToolPlayer {
  def fromChppPlayer(player: Player): ToolPlayer = {
    ToolPlayer(
      playerId = player.playerPart.playerId,
      firstName = player.playerPart.firstName,
      lastName = player.playerPart.lastName,
      age = s"${player.playerPart.age}y ${player.playerPart.ageDays}d",
      TSI = player.playerPart.TSI,
      playerForm = player.playerPart.playerForm,
      experience = player.playerPart.experience,
      loyalty = player.playerPart.loyalty,
      motherClubBonus = player.playerPart.motherClubBonus,
      leadership = player.playerPart.leadership,
      salary = player.playerPart.salary,
      isAbroad = player.playerPart.isAbroad,
      aggreeability = player.playerPart.aggreeability,
      aggressiveness = player.playerPart.aggressiveness,
      honesty = player.playerPart.honesty,
      staminaSkill = player.playerSkills.staminaSkill,
      keeperSkill = player.playerSkills.keeperSkill,
      playmakerSkill = player.playerSkills.playmakerSkill,
      scorerSkill = player.playerSkills.scorerSkill,
      passingSkill = player.playerSkills.passingSkill,
      wingerSkill = player.playerSkills.wingerSkill,
      defenderSkill = player.playerSkills.defenderSkill,
      setPiecesSkill = player.playerSkills.setPiecesSkill,
      cards = player.cards,
      injuryLevel = player.injuryLevel
    )
  }
}

case class ToolPlayer(
                       playerId: Long,
                       firstName: String,
                       lastName: String,
                       age: String,
                       TSI: Int,
                       playerForm: Int,
                       experience: Int,
                       loyalty: Int,
                       motherClubBonus: Boolean,
                       leadership: Int,
                       salary: Int,
                       isAbroad: Int,
                       aggreeability: Int,
                       aggressiveness: Int,
                       honesty: Int,
                       staminaSkill: Int,
                       keeperSkill: Int,
                       playmakerSkill: Int,
                       scorerSkill: Int,
                       passingSkill: Int,
                       wingerSkill: Int,
                       defenderSkill: Int,
                       setPiecesSkill: Int,
                       cards: Int,
                       injuryLevel: Option[Int],
                     ) derives JsonEncoder
