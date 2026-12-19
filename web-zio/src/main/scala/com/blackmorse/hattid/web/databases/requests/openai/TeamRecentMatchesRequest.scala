package com.blackmorse.hattid.web.databases.requests.openai

import anorm.RowParser
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.openai.TeamRecentMatch
import sqlbuilder.{Select, SqlBuilder}

// The last league and cup matches of any team, with formations, tactics and ratings of both sides
object TeamRecentMatchesRequest extends ClickhouseRequest[TeamRecentMatch] {
  // match_details is sorted by (season, league_id, ...), not by team, and seasons differ between countries.
  // Limiting the date is the cheap way to skip old data. A season lasts 16 weeks, so this covers more than one
  val recentDays = 150

  override val rowParser: RowParser[TeamRecentMatch] = TeamRecentMatch.mapper

  private val setupFields = Seq("formation", "tactic_type", "tactic_skill", "rating_midfield",
    "rating_right_def", "rating_mid_def", "rating_left_def", "rating_right_att", "rating_mid_att", "rating_left_att",
    "rating_indirect_set_pieces_def", "rating_indirect_set_pieces_att")

  def builder(teamId: Long, count: Int): SqlBuilder = {
    import sqlbuilder.SqlBuilder.implicits.*

    val fields = Seq("season", "league_id", "match_id", "time", "round", "cup_level", "cup_level_index", "team_name",
      "is_home_match", "opposite_team_id", "opposite_team_name", "goals", "enemy_goals") ++
      setupFields ++ setupFields.map("opposite_" + _)

    Select(fields.map(stringToField)*)
      .from("hattrick.match_details")
      .where
        .teamId(teamId)
        .and(s"dt >= today() - $recentDays")
      .orderBy("time".desc)
      .limit(count)
  }

  def execute(teamId: Long, count: Int): DBIO[List[TeamRecentMatch]] = wrapErrors {
    RestClickhouseDAO.executeZIO(builder(teamId, count).sqlWithParameters().build, rowParser)
  }
}
