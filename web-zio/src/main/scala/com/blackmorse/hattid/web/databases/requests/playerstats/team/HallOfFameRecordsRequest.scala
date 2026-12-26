package com.blackmorse.hattid.web.databases.requests.playerstats.team

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.Roles
import com.blackmorse.hattid.web.databases.requests.model.player.HallOfFameRecord
import sqlbuilder.{NestedSelect, Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

object HallOfFameRecordsRequest extends ClickhouseRequest[HallOfFameRecord]:
  override val rowParser: RowParser[HallOfFameRecord] =
    (get[String]("category") ~ get[Long]("player_id") ~ get[Long]("value") ~ get[Long]("record_match_id") ~
      get[String]("record_match_date") ~ get[Int]("record_role"))
      .map { case category ~ playerId ~ value ~ matchId ~ matchDate ~ role =>
        HallOfFameRecord(category, playerId, value, Option.when(matchId > 0)(matchId),
          Option.when(matchDate.nonEmpty)(matchDate), Roles.mapping.get(role).filter(_ != "none"))
      }

  def builder(teamId: Long): SqlBuilder =
    val role = ClickhouseRequest.roleIdCase("role_id")
    val playerRecords = NestedSelect(
      "player_id",
      "uniqExact(match_id)" `as` "appearances",
      "sum(goals)" `as` "goals_scored",
      "max(rating)" `as` "best_rating",
      s"arrayFirst(role -> role != 0, topK(7)($role))" `as` "primary_role",
      s"argMax((match_id, toString(dt), $role), (rating, time, match_id))" `as` "best_match"
    ).from("hattrick.player_stats")
      .where.teamId(teamId).and("played_minutes > 0")
      .groupBy("player_id")

    Select(
      "player_id",
      """arrayJoin([
        |  ('legend', appearances, toUInt64(0), '', primary_role),
        |  ('goalMachine', goals_scored, toUInt64(0), '', primary_role),
        |  ('starPerformer', toUInt64(best_rating), best_match.1, best_match.2, best_match.3)
        |])""".stripMargin `as` "record",
      "record.1" `as` "category",
      "record.2" `as` "value",
      "record.3" `as` "record_match_id",
      "record.4" `as` "record_match_date",
      "record.5" `as` "record_role"
    ).from(playerRecords)
      .orderBy("value".desc, "player_id".asc)
      .limitBy(1, "category")

  def execute(teamId: Long): DBIO[List[HallOfFameRecord]] =
    wrapErrors(RestClickhouseDAO.executeZIO(builder(teamId).sqlWithParameters().build, rowParser))
      .map(_.filter(_.value > 0))
