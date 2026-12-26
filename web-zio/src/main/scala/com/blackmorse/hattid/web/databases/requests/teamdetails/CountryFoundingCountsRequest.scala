package com.blackmorse.hattid.web.databases.requests.teamdetails

import anorm.RowParser
import anorm.SqlParser.get
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import sqlbuilder.{Select, SqlBuilder}

object CountryFoundingCountsRequest extends ClickhouseRequest[(Long, Long)] {
  override val rowParser: RowParser[(Long, Long)] =
    (get[Long]("team_count") ~ get[Long]("younger_count")).map(anorm.SqlParser.flatten)

  def builder(leagueId: Int, season: Int, round: Int, foundedEpochDay: Long): SqlBuilder = {
    import SqlBuilder.implicits.*

    Select(
      "uniqExact(team_id)" `as` "team_count",
      s"uniqExactIf(team_id, founded_date > toDate($foundedEpochDay))" `as` "younger_count"
    )
      .from("hattrick.team_details")
      .where
      .leagueId(leagueId)
      .season(season)
      .round(round)
  }

  def execute(leagueId: Int, season: Int, round: Int, foundedEpochDay: Long): DBIO[Option[(Long, Long)]] =
    wrapErrorsOpt {
      RestClickhouseDAO.executeSingleOptZIO(builder(leagueId, season, round, foundedEpochDay).sqlWithParameters().build, rowParser)
    }
}
