package com.blackmorse.hattid.web.databases.requests.playerstats.player

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.player.PlayerSnapshot
import sqlbuilder.{Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*
import zio.ZIO

object LatestPlayerSnapshotsRequest extends ClickhouseRequest[PlayerSnapshot]:
  override val rowParser: RowParser[PlayerSnapshot] =
    (get[Long]("player_id") ~ get[String]("first_name") ~ get[String]("last_name") ~ get[Int]("age_in_days") ~
      get[Long]("team_id") ~ get[String]("team_name") ~ get[String]("observed_on") ~ get[Int]("nationality"))
      .map { case playerId ~ firstName ~ lastName ~ age ~ teamId ~ teamName ~ observedOn ~ nationality =>
        PlayerSnapshot(playerId, firstName, lastName, age, teamId, teamName, observedOn, nationality)
      }

  def builder: SqlBuilder =
    Select("player_id", "first_name", "last_name", "age * 112 + days" `as` "age_in_days",
      "team_id", "team_name", "toString(dt)" `as` "observed_on", "nationality")
      .from("hattrick.player_stats")
      .where.and("player_id IN ({playerIds})")
      .orderBy("season".desc, "round".desc, "time".desc, "match_id".desc, "team_id".asc)
      .limitBy(1, "player_id")

  def execute(playerIds: List[Long]): DBIO[List[PlayerSnapshot]] =
    if playerIds.isEmpty then ZIO.succeed(Nil)
    else wrapErrors(RestClickhouseDAO.executeZIO(
      builder.sqlWithParameters().build.on("playerIds" -> playerIds), rowParser))
