package com.blackmorse.hattid.web.databases.requests.matchdetails

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.sql.Fields.{hatstats, oppositeHatstats}
import zio.test.*

object ClubBestMatchesRequestSpec extends ZIOSpecDefault:
  def spec = suite("ClubBestMatchesRequest")(
    test("selects one rated match per record from the club's perspective across all seasons") {
      val sql = ClubBestMatchesRequest.builder(2459855).sqlWithParameters().sql

      sql.normalizeEqualTo(
        s"""
           |SELECT season, league_id, dt, round, team_name, team_id, league_unit_name, league_unit_id,
           |  opposite_team_name, opposite_team_id, match_id, is_home_match, goals, enemy_goals,
           |  formation, opposite_formation, tactic_type, tactic_skill, opposite_tactic_type, opposite_tactic_skill,
           |  rating_midfield, rating_right_def, rating_mid_def, rating_left_def, rating_right_att, rating_mid_att,
           |  rating_left_att, rating_indirect_set_pieces_def, rating_indirect_set_pieces_att,
           |  opposite_rating_midfield, opposite_rating_left_def, opposite_rating_mid_def, opposite_rating_right_def,
           |  opposite_rating_left_att, opposite_rating_mid_att, opposite_rating_right_att,
           |  opposite_rating_indirect_set_pieces_def, opposite_rating_indirect_set_pieces_att, cup_level,
           |  toString(dt) as match_date,
           |  toInt32(${hatstats.name}) as club_hatstats, toInt32(${oppositeHatstats.name}) as opponent_hatstats,
           |  arrayJoin([
           |    ('bestMatch', club_hatstats),
           |    ('strongestOpponent', if(goals > enemy_goals, opponent_hatstats, 0)),
           |    ('surprisingWin', if(goals > enemy_goals, opponent_hatstats - club_hatstats, 0))
           |  ]) as record, record.1 as category, record.2 as value
           |FROM hattrick.match_details
           |WHERE ((team_id = {main_team_id_0}) AND (opposite_team_id > 0)
           |  AND (club_hatstats > 0) AND (value > 0))
           |ORDER BY value DESC, season DESC, time DESC, match_id DESC
           |LIMIT 1 BY category
           |""".stripMargin
      )
    }
  )
