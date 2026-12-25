package com.blackmorse.hattid.web.databases.requests.matchdetails

import anorm.RowParser
import com.blackmorse.hattid.web.databases.requests.model.team.SeriesTeamRatings
import com.blackmorse.hattid.web.databases.sql.Fields
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import sqlbuilder.{Select, SqlBuilder}

object SeriesTeamRatingsRequest extends ClickhouseRequest[SeriesTeamRatings] {
  override val rowParser: RowParser[SeriesTeamRatings] = SeriesTeamRatings.mapper

  def builder(season: Int, leagueId: Int, divisionLevel: Int, leagueUnitId: Long, round: Int): SqlBuilder = {
    import SqlBuilder.implicits.*

    Select(
      "team_id",
      s"max(${Fields.hatstats.name})" `as` "hatstats",
      "max(rating_midfield)" `as` "midfield",
      "max(rating_right_def + rating_left_def + rating_mid_def)" `as` "defense",
      "max(rating_right_att + rating_left_att + rating_mid_att)" `as` "attack"
    )
      .from("hattrick.match_details")
      .where
      .season(season)
      .leagueId(leagueId)
      .divisionLevel(divisionLevel)
      .leagueUnitId(leagueUnitId)
      .round(round)
      .isLeagueMatch
      .groupBy("team_id")
  }

  def execute(season: Int, leagueId: Int, divisionLevel: Int, leagueUnitId: Long, round: Int): DBIO[List[SeriesTeamRatings]] =
    wrapErrors {
      RestClickhouseDAO.executeZIO(builder(season, leagueId, divisionLevel, leagueUnitId, round).sqlWithParameters().build, rowParser)
    }
}
