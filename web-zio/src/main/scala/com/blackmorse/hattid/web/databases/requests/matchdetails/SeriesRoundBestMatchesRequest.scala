package com.blackmorse.hattid.web.databases.requests.matchdetails

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.implicits.*
import com.blackmorse.hattid.web.databases.requests.model.`match`.{SeriesRatedMatch, TeamMatch}
import com.blackmorse.hattid.web.databases.requests.{ClickhouseRequest, OrderingKeyPath}
import com.blackmorse.hattid.web.databases.sql.Fields.{hatstats, oppositeHatstats}
import sqlbuilder.{Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

object SeriesRoundBestMatchesRequest extends ClickhouseRequest[SeriesRatedMatch]:
  override val rowParser: RowParser[SeriesRatedMatch] =
    (get[Int]("combined_hatstats") ~ get[String]("match_date") ~ TeamMatch.mapper)
      .map { case total ~ date ~ matc => SeriesRatedMatch(total, date, matc) }

  def builder(season: Int, series: OrderingKeyPath): SqlBuilder =
    val ratingFields = Seq(
      "toString(dt)" `as` "match_date",
      hatstats.toInt32 `as` "team_hatstats",
      oppositeHatstats.toInt32 `as` "opponent_hatstats",
      "if(least(team_hatstats, opponent_hatstats) > 0, team_hatstats + opponent_hatstats, 0)" `as` "combined_hatstats"
    )
    Select((TeamMatchesRequest.matchFields ++ ratingFields)*)
      .from("hattrick.match_details")
      .where.season(season)
      .orderingKeyPath(series)
      .isLeagueMatch
      .and("opposite_team_id > 0")
      .orderBy("combined_hatstats".desc, "round".desc, "match_id".desc, "team_id".asc)
      .limitBy(1, "round")

  def execute(season: Int, series: OrderingKeyPath): DBIO[List[SeriesRatedMatch]] =
    wrapErrors(RestClickhouseDAO.executeZIO(builder(season, series).sqlWithParameters().build, rowParser))
