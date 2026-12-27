package com.blackmorse.hattid.web.databases.requests.matchdetails

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.`match`.TeamMatch
import com.blackmorse.hattid.web.databases.sql.Fields.{hatstats, oppositeHatstats}
import com.blackmorse.hattid.web.models.web.teams.ClubBestMatch
import sqlbuilder.{Field, Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

object ClubBestMatchesRequest extends ClickhouseRequest[ClubBestMatch]:
  override val rowParser: RowParser[ClubBestMatch] =
    (get[String]("category") ~ get[Int]("value") ~ get[Int]("cup_level") ~ get[String]("match_date") ~ TeamMatch.mapper)
      .map { case category ~ value ~ cupLevel ~ matchDate ~ teamMatch =>
        ClubBestMatch(category, value, cupLevel > 0, matchDate, teamMatch)
      }

  def builder(teamId: Long): SqlBuilder =
    val recordFields = Seq[Field](
      "cup_level",
      "toString(dt)" `as` "match_date",
      hatstats.toInt32 `as` "club_hatstats",
      oppositeHatstats.toInt32 `as` "opponent_hatstats",
      """arrayJoin([
        |  ('bestMatch', club_hatstats),
        |  ('strongestOpponent', if(goals > enemy_goals, opponent_hatstats, 0)),
        |  ('surprisingWin', if(goals > enemy_goals, opponent_hatstats - club_hatstats, 0))
        |])""".stripMargin `as` "record",
      "record.1" `as` "category",
      "record.2" `as` "value"
    )

    Select((TeamMatchesRequest.matchFields ++ recordFields)*)
      .from("hattrick.match_details")
      .where.teamId(teamId)
      .and("opposite_team_id > 0")
      .and("club_hatstats > 0")
      .and("value > 0")
      .orderBy("value".desc, "season".desc, "time".desc, "match_id".desc)
      .limitBy(1, "category")

  def execute(teamId: Long): DBIO[List[ClubBestMatch]] =
    wrapErrors(RestClickhouseDAO.executeZIO(builder(teamId).sqlWithParameters().build, rowParser))
