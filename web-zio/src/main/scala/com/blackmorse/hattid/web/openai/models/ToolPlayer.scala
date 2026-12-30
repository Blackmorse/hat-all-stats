package com.blackmorse.hattid.web.openai.models

import chpp.players.models.Player
import zio.json.JsonEncoder

import java.text.SimpleDateFormat
import java.util.{Date, TimeZone}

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
      injuryLevel = player.injuryLevel,
      speciality = specialities.getOrElse(player.speciality, s"speciality ${player.speciality}"),
      lastMatch = player.lastMatch.map(lastMatch => ToolPlayerLastMatch(
        matchId = lastMatch.matchId,
        date = formatDate(lastMatch.date),
        position = lastMatch.positionCode.toString.toIntOption.map(ToolLineups.positionName).getOrElse(lastMatch.positionCode.toString),
        minutes = lastMatch.playedMinutes,
        stars = lastMatch.rating,
        starsAtEnd = lastMatch.ratingEndOfMatch))
    )
  }

  // CHPP Specialty ids
  private val specialities = Map(
    0 -> "none",
    1 -> "technical",
    2 -> "quick",
    3 -> "powerful",
    4 -> "unpredictable",
    5 -> "head",
    6 -> "resilient",
    8 -> "support",
  )

  // CHPP dates are parsed as CET (BaseXmlMapper)
  private def formatDate(date: Date): String = {
    val format = new SimpleDateFormat("yyyy-MM-dd HH:mm")
    format.setTimeZone(TimeZone.getTimeZone("CET"))
    format.format(date)
  }
}

case class ToolPlayerLastMatch(matchId: Long,
                               date: String,
                               position: String,
                               minutes: Int,
                               stars: Double,
                               starsAtEnd: Double) derives JsonEncoder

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
                        keeperSkill: Option[Int],
                        playmakerSkill: Option[Int],
                        scorerSkill: Option[Int],
                        passingSkill: Option[Int],
                        wingerSkill: Option[Int],
                        defenderSkill: Option[Int],
                        setPiecesSkill: Option[Int],
                       cards: Int,
                       injuryLevel: Option[Int],
                       speciality: String,
                       lastMatch: Option[ToolPlayerLastMatch],
                     ) derives JsonEncoder
