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
      get[Long]("team_id") ~ get[String]("team_name") ~ get[String]("observed_on") ~ get[Int]("nationality") ~
      get[Int]("league_id") ~ get[Int]("division_level") ~ get[Int]("league_unit_id") ~ get[String]("league_unit_name") ~
      get[Int]("season") ~ get[Int]("round") ~ get[Long]("salary") ~ get[Int]("tsi") ~ get[Int]("injury_level"))
      .map { case playerId ~ firstName ~ lastName ~ age ~ teamId ~ teamName ~ observedOn ~ nationality ~
        leagueId ~ divisionLevel ~ leagueUnitId ~ leagueUnitName ~ season ~ round ~ salary ~ tsi ~ injuryLevel =>
        PlayerSnapshot(playerId, firstName, lastName, age, teamId, teamName, observedOn, nationality,
          leagueId, divisionLevel, leagueUnitId, leagueUnitName, season, round, salary, tsi, injuryLevel)
      }

  def builder: SqlBuilder =
    Select("player_id", "first_name", "last_name", "age * 112 + days" `as` "age_in_days",
      "team_id", "team_name", "toString(dt)" `as` "observed_on", "nationality",
      "league_id", "division_level", "league_unit_id", "league_unit_name", "season", "round", "salary", "tsi", "injury_level")
      .from("hattrick.player_stats")
      .where.and("player_id IN ({playerIds})")
      .orderBy("season".desc, "time".desc, "round".desc, "match_id".desc, "team_id".asc)
      .limitBy(1, "player_id")

  def execute(playerIds: List[Long]): DBIO[List[PlayerSnapshot]] =
    if playerIds.isEmpty then ZIO.succeed(Nil)
    else wrapErrors(RestClickhouseDAO.executeZIO(
      builder.sqlWithParameters().build.on("playerIds" -> playerIds), rowParser))
