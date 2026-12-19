package com.blackmorse.hattid.web.databases.requests.model.openai

import anorm.SqlParser.get
import anorm.{RowParser, ~}

import java.util.Date

// Sector ratings in the CHPP scale: 1 = disastrous (very low), +1 for every sublevel
case class SectorRatings(midfield: Int,
                         rightDefense: Int,
                         centralDefense: Int,
                         leftDefense: Int,
                         rightAttack: Int,
                         centralAttack: Int,
                         leftAttack: Int,
                         setPiecesDefense: Int,
                         setPiecesAttack: Int)

case class TeamSetup(formation: String, tacticType: Int, tacticSkill: Int, ratings: SectorRatings)

// A row of hattrick.match_details: one match from the point of view of one team
case class TeamRecentMatch(season: Int,
                           leagueId: Int,
                           matchId: Long,
                           time: Date,
                           round: Int,
                           cupLevel: Int,
                           cupLevelIndex: Int,
                           teamName: String,
                           isHomeMatch: Boolean,
                           opponentId: Long,
                           opponentName: String,
                           goals: Int,
                           opponentGoals: Int,
                           team: TeamSetup,
                           opponent: TeamSetup)

object TeamRecentMatch {
  private def setup(prefix: String): RowParser[TeamSetup] =
    get[String](s"${prefix}formation") ~
    get[Int](s"${prefix}tactic_type") ~
    get[Int](s"${prefix}tactic_skill") ~
    get[Int](s"${prefix}rating_midfield") ~
    get[Int](s"${prefix}rating_right_def") ~
    get[Int](s"${prefix}rating_mid_def") ~
    get[Int](s"${prefix}rating_left_def") ~
    get[Int](s"${prefix}rating_right_att") ~
    get[Int](s"${prefix}rating_mid_att") ~
    get[Int](s"${prefix}rating_left_att") ~
    get[Int](s"${prefix}rating_indirect_set_pieces_def") ~
    get[Int](s"${prefix}rating_indirect_set_pieces_att") map {
      case formation ~ tacticType ~ tacticSkill ~ midfield ~ rightDef ~ midDef ~ leftDef ~
        rightAtt ~ midAtt ~ leftAtt ~ setPiecesDef ~ setPiecesAtt =>
        TeamSetup(formation, tacticType, tacticSkill,
          SectorRatings(midfield, rightDef, midDef, leftDef, rightAtt, midAtt, leftAtt, setPiecesDef, setPiecesAtt))
    }

  val mapper: RowParser[TeamRecentMatch] =
    get[Int]("season") ~
    get[Int]("league_id") ~
    get[Long]("match_id") ~
    get[Date]("time") ~
    get[Int]("round") ~
    get[Int]("cup_level") ~
    get[Int]("cup_level_index") ~
    get[String]("team_name") ~
    get[String]("is_home_match") ~
    get[Long]("opposite_team_id") ~
    get[String]("opposite_team_name") ~
    get[Int]("goals") ~
    get[Int]("enemy_goals") ~
    setup("") ~
    setup("opposite_") map {
      case season ~ leagueId ~ matchId ~ time ~ round ~ cupLevel ~ cupLevelIndex ~ teamName ~ isHomeMatch ~
        opponentId ~ opponentName ~ goals ~ opponentGoals ~ team ~ opponent =>
        TeamRecentMatch(season, leagueId, matchId, time, round, cupLevel, cupLevelIndex, teamName,
          isHomeMatch == "home", opponentId, opponentName, goals, opponentGoals, team, opponent)
    }
}

// A row of hattrick.player_stats: one player of the team in one match
case class MatchPlayer(matchId: Long,
                       playerId: Long,
                       firstName: String,
                       lastName: String,
                       roleId: Int,
                       playedMinutes: Int,
                       // Stars multiplied by 10
                       rating: Int,
                       ratingEndOfMatch: Int,
                       // -1 when the player is not injured
                       injuryLevel: Int,
                       yellowCards: Int,
                       redCards: Int,
                       goals: Int,
                       // The minute the player left the match, -1 (or 0 for players who didn't play) if played to the end
                       leftMinute: Int,
                       startingLineup: Boolean)

object MatchPlayer {
  val mapper: RowParser[MatchPlayer] =
    get[Long]("match_id") ~
    get[Long]("player_id") ~
    get[String]("first_name") ~
    get[String]("last_name") ~
    get[Int]("role_id") ~
    get[Int]("played_minutes") ~
    get[Int]("rating") ~
    get[Int]("rating_end_of_match") ~
    get[Int]("injury_level") ~
    get[Int]("yellow_cards") ~
    get[Int]("red_cards") ~
    get[Int]("goals") ~
    get[Int]("left_minute") ~
    get[Int]("starting_lineup") map {
      case matchId ~ playerId ~ firstName ~ lastName ~ roleId ~ playedMinutes ~ rating ~ ratingEndOfMatch ~
        injuryLevel ~ yellowCards ~ redCards ~ goals ~ leftMinute ~ startingLineup =>
        MatchPlayer(matchId, playerId, firstName, lastName, roleId, playedMinutes, rating, ratingEndOfMatch,
          injuryLevel, yellowCards, redCards, goals, leftMinute, startingLineup == 1)
    }
}
