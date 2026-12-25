package com.blackmorse.hattid.web.databases.requests.model.team

import anorm.{RowParser, ~}
import anorm.SqlParser.get

case class SeriesTeamRatings(teamId: Long, hatstats: Int, midfield: Int, defense: Int, attack: Int)

object SeriesTeamRatings {
  val mapper: RowParser[SeriesTeamRatings] =
    (get[Long]("team_id") ~ get[Int]("hatstats") ~ get[Int]("midfield") ~ get[Int]("defense") ~ get[Int]("attack")).map {
      case teamId ~ hatstats ~ midfield ~ defense ~ attack => SeriesTeamRatings(teamId, hatstats, midfield, defense, attack)
    }
}
