package com.blackmorse.hattid.web.databases.requests.model.team

import anorm.{RowParser, ~}
import anorm.SqlParser.get

case class RoundStrengthRatings(round: Int, teamId: Long, matchCount: Long,
                                attackTotal: Double, defenseTotal: Double, midfieldTotal: Double)

object RoundStrengthRatings {
  val mapper: RowParser[RoundStrengthRatings] =
    (get[Int]("round") ~ get[Long]("team_id") ~ get[Long]("match_count") ~
      get[Double]("attack_total") ~ get[Double]("defense_total") ~ get[Double]("midfield_total")).map {
      case round ~ teamId ~ count ~ attack ~ defense ~ midfield =>
        RoundStrengthRatings(round, teamId, count, attack, defense, midfield)
    }
}
