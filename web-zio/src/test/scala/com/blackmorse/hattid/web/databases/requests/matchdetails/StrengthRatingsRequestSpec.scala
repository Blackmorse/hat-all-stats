package com.blackmorse.hattid.web.databases.requests.matchdetails

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object StrengthRatingsRequestSpec extends ZIOSpecDefault:
  private val matchRatings = """
    |SELECT round, team_id, avg((rating_left_att + rating_mid_att + rating_right_att) / 3) as attack,
    |  avg((rating_left_def + rating_mid_def + rating_right_def) / 3) as defense, avg(rating_midfield) as midfield
    |FROM hattrick.match_details
    |""".stripMargin

  def spec = suite("StrengthRatingsRequest")(
    test("summarizes rated league matches by round for the entire division") {
      val sql = StrengthRatingsRequest.builder(92, 1, 2, None).sqlWithParameters().sql
      sql.normalizeEqualTo(
        s"""
           |SELECT round, toUInt64(0) as team_id, countIf(attack > 0 OR defense > 0 OR midfield > 0) as match_count, sum(attack) as attack_total,
           |  sum(defense) as defense_total, sum(midfield) as midfield_total
           |FROM ($matchRatings
           |  WHERE ((season = {nested_req_season_0}) AND (league_id = {nested_req_league_id_1})
           |    AND (division_level = {nested_req_division_level_2}) AND (cup_level = {nested_req_cup_level_4}))
           |  GROUP BY round, team_id, match_id)
           |GROUP BY round
           |""".stripMargin
      )
    },
    test("keeps each team's league ratings separate in the selected series") {
      val sql = StrengthRatingsRequest.builder(92, 1, 2, Some(300L)).sqlWithParameters().sql
      sql.normalizeEqualTo(
        s"""
           |SELECT round, team_id, countIf(attack > 0 OR defense > 0 OR midfield > 0) as match_count, sum(attack) as attack_total,
           |  sum(defense) as defense_total, sum(midfield) as midfield_total
           |FROM ($matchRatings
           |  WHERE ((season = {nested_req_season_0}) AND (league_id = {nested_req_league_id_1})
           |    AND (division_level = {nested_req_division_level_2}) AND (league_unit_id = {nested_req_league_unit_id_3})
           |    AND (cup_level = {nested_req_cup_level_4}))
           |  GROUP BY round, team_id, match_id)
           |GROUP BY round, team_id
           |""".stripMargin
      )
    }
  )
