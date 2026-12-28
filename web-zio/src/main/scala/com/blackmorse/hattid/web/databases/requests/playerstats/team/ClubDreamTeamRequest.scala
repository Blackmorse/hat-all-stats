package com.blackmorse.hattid.web.databases.requests.playerstats.team

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.player.DreamTeamPlayer
import com.blackmorse.hattid.web.models.web.teams.ClubDreamTeamCandidate
import sqlbuilder.{Field, NestedSelect, Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

object ClubDreamTeamRequest extends ClickhouseRequest[ClubDreamTeamCandidate]:
  override val rowParser: RowParser[ClubDreamTeamCandidate] =
    (DreamTeamPlayer.mapper ~ get[String]("category") ~ get[Long]("value"))
      .map { case player ~ category ~ value => ClubDreamTeamCandidate(player, category, value) }

  private val matchFields = Seq(
    "rating", "rating_end_of_match", "first_name", "last_name", "nationality",
    "team_id", "team_name", "league_id", "league_unit_id", "league_unit_name", "round"
  )

  def builder(teamId: Long): SqlBuilder =
    val playerPositions = NestedSelect(
      "player_id",
      ClickhouseRequest.roleIdCase("role_id") `as` "role",
      // Merge match IDs so a player who changes position in a match is counted only once.
      "uniqExactMerge(uniqExactState(match_id)) OVER (PARTITION BY player_id)" `as` "appearances",
      "sum(sum(goals)) OVER (PARTITION BY player_id)" `as` "goals_scored",
      s"argMax((${matchFields.mkString(", ")}), (rating, rating_end_of_match, time, match_id))" `as` "best_match"
    ).from("hattrick.player_stats")
      .where.teamId(teamId).and("played_minutes > 0")
      .groupBy("player_id", "role")

    val bestMatchFields = matchFields.zipWithIndex.map { case (field, index) =>
      s"best_match.${index + 1}" `as` field
    }

    val fields = Seq[Field]("player_id", "role") ++ bestMatchFields ++ Seq(
      """arrayJoin([
        |  ('performers', toUInt64(best_match.1)),
        |  ('goalMachines', goals_scored),
        |  ('legends', appearances)
        |])""".stripMargin `as` "ranking",
      "ranking.1" `as` "category",
      "ranking.2" `as` "value"
    )

    Select(fields*).from(playerPositions)
      .where.and("role != 0")
      .orderBy("value".desc, "rating".desc, "rating_end_of_match".desc, "player_id".asc)
      .limitBy(9, "category, role")

  def execute(teamId: Long): DBIO[List[ClubDreamTeamCandidate]] =
    wrapErrors(RestClickhouseDAO.executeZIO(builder(teamId).sqlWithParameters().build, rowParser))
