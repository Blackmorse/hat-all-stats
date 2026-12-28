package com.blackmorse.hattid.web.databases.requests.playerstats.team

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.Roles
import com.blackmorse.hattid.web.models.web.teams.{ClubDreamTeamCandidate, ClubDreamTeamPlayer, ClubDreamTeamPlayerKey, ClubDreamTeamType}
import sqlbuilder.{Field, Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

object ClubDreamTeamRequest extends ClickhouseRequest[ClubDreamTeamCandidate]:
  override val rowParser: RowParser[ClubDreamTeamCandidate] =
    (get[Long]("player_id") ~ get[String]("first_name") ~ get[String]("last_name") ~
      get[Int]("nationality") ~ get[Int]("role") ~ get[Int]("rating") ~ get[Long]("value"))
      .map { case playerId ~ firstName ~ lastName ~ nationality ~ role ~ rating ~ value =>
        val playerKey = ClubDreamTeamPlayerKey(playerId, firstName, lastName, nationality)
        ClubDreamTeamCandidate(ClubDreamTeamPlayer(playerKey, Roles.mapping(role), rating), value)
      }

  def builder(teamId: Long, dreamTeamType: ClubDreamTeamType): SqlBuilder =
    val role = ClickhouseRequest.roleIdCase("role_id")
    val playerFields = Seq[Field](
      "player_id",
      s"anyHeavy($role AS role_inner)" `as` "role",
      "anyHeavy(first_name)" `as` "first_name",
      "anyHeavy(last_name)" `as` "last_name",
      "anyHeavy(nationality)" `as` "nationality"
    )

    val (rankingFields, tieBreakers) = dreamTeamType match
      case ClubDreamTeamType.Performers =>
        (Seq(
          "max((player_stats.rating, rating_end_of_match, match_id))" `as` "max_value",
          "max_value.1" `as` "rating",
          "rating" `as` "value"
        ), Seq("max_value.2".desc))
      case ClubDreamTeamType.GoalMachines =>
        (Seq("max(rating)" `as` "rating", "sum(goals)" `as` "value"), Seq("rating".desc))
      case ClubDreamTeamType.Legends =>
        (Seq("max(rating)" `as` "rating", "uniqExact(match_id)" `as` "value"), Seq("rating".desc))

    Select((playerFields ++ rankingFields)*).from("hattrick.player_stats")
      .where.teamId(teamId).and("played_minutes > 0").and("role_inner != 0")
      .groupBy("player_id")
      .orderBy((Seq("value".desc) ++ tieBreakers :+ "player_id".asc)*)
      .limitBy(5, "role")

  def execute(teamId: Long, dreamTeamType: ClubDreamTeamType): DBIO[List[ClubDreamTeamCandidate]] =
    wrapErrors(RestClickhouseDAO.executeZIO(builder(teamId, dreamTeamType).sqlWithParameters().build, rowParser))
