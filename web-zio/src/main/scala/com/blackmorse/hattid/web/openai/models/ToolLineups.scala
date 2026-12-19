package com.blackmorse.hattid.web.openai.models

import com.blackmorse.hattid.web.databases.requests.model.openai.{MatchPlayer, SectorRatings, TeamRecentMatch, TeamSetup}
import zio.json.JsonEncoder

import java.text.SimpleDateFormat
import java.util.{Date, TimeZone}

// Sector ratings as Hattrick levels: 1.0 = disastrous (very low) ... 20.0 = divine (very low),
// the fractions .25/.5/.75 are the low/high/very high sublevels
case class ToolSectorRatings(midfield: Double,
                             rightDefense: Double,
                             centralDefense: Double,
                             leftDefense: Double,
                             rightAttack: Double,
                             centralAttack: Double,
                             leftAttack: Double,
                             setPiecesDefense: Double,
                             setPiecesAttack: Double) derives JsonEncoder

case class ToolTeamSetup(formation: String, tactic: String, tacticSkill: Int, ratings: ToolSectorRatings) derives JsonEncoder

case class ToolLineupPlayer(playerId: Long,
                            name: String,
                            position: String,
                            minutes: Int,
                            stars: Double,
                            starsAtEnd: Double,
                            // The minute a starter was substituted, injured or sent off
                            leftAtMinute: Option[Int],
                            goals: Int,
                            yellowCards: Int,
                            redCards: Int,
                            injured: Boolean) derives JsonEncoder

case class ToolLineupMatch(matchId: Long,
                           date: String,
                           matchType: String,
                           round: Int,
                           home: Boolean,
                           opponentId: Long,
                           opponentName: String,
                           goals: Int,
                           opponentGoals: Int,
                           setup: ToolTeamSetup,
                           opponentSetup: ToolTeamSetup,
                           startingLineup: Seq[ToolLineupPlayer],
                           substitutes: Seq[ToolLineupPlayer]) derives JsonEncoder

case class ToolLineups(teamId: Long, teamName: Option[String], matches: Seq[ToolLineupMatch]) derives JsonEncoder

object ToolLineups {
  val maxCount = 10

  // CHPP MatchRoleId of the field positions
  private val positions = Map(
    100 -> "keeper",
    101 -> "right back",
    102 -> "right central defender",
    103 -> "central defender",
    104 -> "left central defender",
    105 -> "left back",
    106 -> "right winger",
    107 -> "right inner midfielder",
    108 -> "central inner midfielder",
    109 -> "left inner midfielder",
    110 -> "left winger",
    111 -> "right forward",
    112 -> "central forward",
    113 -> "left forward",
  )

  def positionName(roleId: Int): String = positions.getOrElse(roleId, s"role $roleId")

  private val tactics = Map(
    0 -> "normal",
    1 -> "pressing",
    2 -> "counter-attacks",
    3 -> "attack in the middle",
    4 -> "attack on wings",
    7 -> "play creatively",
    8 -> "long shots",
  )

  private def ratingLevel(rating: Int): Double = if (rating <= 0) 0.0 else 1 + (rating - 1) / 4.0

  private def toolSetup(setup: TeamSetup): ToolTeamSetup = {
    val r: SectorRatings = setup.ratings
    ToolTeamSetup(
      formation = setup.formation,
      tactic = tactics.getOrElse(setup.tacticType, s"tactic ${setup.tacticType}"),
      tacticSkill = setup.tacticSkill,
      ratings = ToolSectorRatings(
        midfield = ratingLevel(r.midfield),
        rightDefense = ratingLevel(r.rightDefense),
        centralDefense = ratingLevel(r.centralDefense),
        leftDefense = ratingLevel(r.leftDefense),
        rightAttack = ratingLevel(r.rightAttack),
        centralAttack = ratingLevel(r.centralAttack),
        leftAttack = ratingLevel(r.leftAttack),
        setPiecesDefense = ratingLevel(r.setPiecesDefense),
        setPiecesAttack = ratingLevel(r.setPiecesAttack)))
  }

  // cup_level 0 is a league match. The cup levels are the same as in CHPP (see ToolMatches)
  private def matchType(m: TeamRecentMatch): String = (m.cupLevel, m.cupLevelIndex) match {
    case (0, _) => "league"
    case (1, _) => "national cup"
    case (2, 1) => "emerald challenger cup"
    case (2, 2) => "ruby challenger cup"
    case (2, 3) => "sapphire challenger cup"
    case (2, _) => "challenger cup"
    case (3, _) => "consolation cup"
    case (level, _) => s"cup level $level"
  }

  private def formatDate(date: Date): String = {
    val format = new SimpleDateFormat("yyyy-MM-dd HH:mm")
    format.setTimeZone(TimeZone.getTimeZone("CET"))
    format.format(date)
  }

  private def toolPlayer(p: MatchPlayer): ToolLineupPlayer =
    ToolLineupPlayer(
      playerId = p.playerId,
      name = s"${p.firstName} ${p.lastName}".trim,
      position = positionName(p.roleId),
      minutes = p.playedMinutes,
      stars = p.rating / 10.0,
      starsAtEnd = p.ratingEndOfMatch / 10.0,
      leftAtMinute = if (p.startingLineup && p.leftMinute > 0) Some(p.leftMinute) else None,
      goals = p.goals,
      yellowCards = p.yellowCards,
      redCards = p.redCards,
      injured = p.injuryLevel >= 0)

  // Matches come newest first. Starters are ordered from the keeper to the forwards, substitutes by minutes
  def fromRows(teamId: Long, matches: Seq[TeamRecentMatch], players: Seq[MatchPlayer]): ToolLineups = {
    val playersByMatch = players.groupBy(_.matchId)
    ToolLineups(
      teamId = teamId,
      teamName = matches.headOption.map(_.teamName),
      matches = matches.map { m =>
        val matchPlayers = playersByMatch.getOrElse(m.matchId, Seq())
        val (starters, substitutes) = matchPlayers.partition(_.startingLineup)
        ToolLineupMatch(
          matchId = m.matchId,
          date = formatDate(m.time),
          matchType = matchType(m),
          round = m.round,
          home = m.isHomeMatch,
          opponentId = m.opponentId,
          opponentName = m.opponentName,
          goals = m.goals,
          opponentGoals = m.opponentGoals,
          setup = toolSetup(m.team),
          opponentSetup = toolSetup(m.opponent),
          startingLineup = starters.sortBy(_.roleId).map(toolPlayer),
          substitutes = substitutes.sortBy(-_.playedMinutes).map(toolPlayer))
      })
  }
}
