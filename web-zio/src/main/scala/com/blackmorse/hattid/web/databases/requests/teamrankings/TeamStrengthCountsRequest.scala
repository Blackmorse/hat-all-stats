package com.blackmorse.hattid.web.databases.requests.teamrankings

import anorm.{RowParser, ~}
import anorm.SqlParser.get
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.*
import sqlbuilder.{Select, SqlBuilder}

case class TeamStrengthCounts(divisionLevel: Int, matchRatings: Long, tsi: Long, rating: Long, powerRating: Long)

object TeamStrengthCountsRequest extends ClickhouseRequest[TeamStrengthCounts] {
  override val rowParser: RowParser[TeamStrengthCounts] =
    (get[Int]("scope_division") ~ get[Long]("match_count") ~ get[Long]("tsi_count") ~
      get[Long]("rating_count") ~ get[Long]("power_rating_count")).map {
      case division ~ matches ~ tsi ~ rating ~ powerRating => TeamStrengthCounts(division, matches, tsi, rating, powerRating)
    }

  def builder(leagueId: Int, season: Int, round: Int): SqlBuilder = {
    import SqlBuilder.implicits.*

    Select(
      "toInt32(if(rank_type = 'league_id', 0, division_level))" `as` "scope_division",
      "uniqExact(team_id)" `as` "match_count",
      "uniqExactIf(team_id, tsi > 0)" `as` "tsi_count",
      "uniqExactIf(team_id, rating > 0)" `as` "rating_count",
      "uniqExactIf(team_id, power_rating > 0)" `as` "power_rating_count"
    ).from("hattrick.team_rankings")
      .where
      .leagueId(leagueId)
      .season(season)
      .round(round)
      .groupBy("scope_division")
  }

  def execute(leagueId: Int, season: Int, round: Int): DBIO[List[TeamStrengthCounts]] = wrapErrors {
    RestClickhouseDAO.executeZIO(builder(leagueId, season, round).sqlWithParameters().build, rowParser)
  }
}
