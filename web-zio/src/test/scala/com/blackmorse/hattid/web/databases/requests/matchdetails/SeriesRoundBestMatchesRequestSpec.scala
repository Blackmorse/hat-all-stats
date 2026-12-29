package com.blackmorse.hattid.web.databases.requests.matchdetails

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import com.blackmorse.hattid.web.databases.sql.Fields.{hatstats, oppositeHatstats}
import zio.test.*

object SeriesRoundBestMatchesRequestSpec extends ZIOSpecDefault:
  def spec = suite("SeriesRoundBestMatchesRequest")(
    test("ranks league matches by combined HatStats and reads one result per recorded round") {
      val series = OrderingKeyPath(leagueId = Some(1), divisionLevel = Some(7), leagueUnitId = Some(38800))
      val sql = SeriesRoundBestMatchesRequest.builder(92, series).sqlWithParameters().sql

      sql.normalizeEqualTo(
        s"""
           |SELECT season, league_id, dt, round, team_name, team_id, league_unit_name, league_unit_id,
           |  opposite_team_name, opposite_team_id, match_id, is_home_match, goals, enemy_goals,
           |  formation, opposite_formation, tactic_type, tactic_skill, opposite_tactic_type, opposite_tactic_skill,
           |  rating_midfield, rating_right_def, rating_mid_def, rating_left_def, rating_right_att, rating_mid_att,
           |  rating_left_att, rating_indirect_set_pieces_def, rating_indirect_set_pieces_att,
           |  opposite_rating_midfield, opposite_rating_left_def, opposite_rating_mid_def, opposite_rating_right_def,
           |  opposite_rating_left_att, opposite_rating_mid_att, opposite_rating_right_att,
           |  opposite_rating_indirect_set_pieces_def, opposite_rating_indirect_set_pieces_att, toString(dt) as match_date,
           |  toInt32(${hatstats.name}) as team_hatstats, toInt32(${oppositeHatstats.name}) as opponent_hatstats,
           |  if(least(team_hatstats, opponent_hatstats) > 0, team_hatstats + opponent_hatstats, 0) as combined_hatstats
           |FROM hattrick.match_details
           |WHERE ((season = {main_season_0}) AND (league_id = {main_league_id_1})
           |  AND (division_level = {main_division_level_2}) AND (league_unit_id = {main_league_unit_id_3})
           |  AND (cup_level = {main_cup_level_5}) AND (opposite_team_id > 0))
           |ORDER BY combined_hatstats DESC, round DESC, match_id DESC, team_id ASC
           |LIMIT 1 BY round
           |""".stripMargin
      )
    }
  )
