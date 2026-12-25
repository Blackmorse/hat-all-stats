package com.blackmorse.hattid.web.databases.requests.matchdetails

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object SeriesTeamRatingsRequestSpec extends ZIOSpecDefault:
  def spec = suite("SeriesTeamRatingsRequest")(
    test("reads four rating metrics once per team in the selected series and league round") {
      val sql = SeriesTeamRatingsRequest.builder(92, 1, 2, 300, 5).sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT team_id, max(rating_midfield * 3 + rating_left_att + rating_right_att + rating_mid_att + rating_left_def + rating_right_def + rating_mid_def) as hatstats,
          |  max(rating_midfield) as midfield, max(rating_right_def + rating_left_def + rating_mid_def) as defense,
          |  max(rating_right_att + rating_left_att + rating_mid_att) as attack
          |FROM hattrick.match_details
          |WHERE ((season = {main_season_0}) AND (league_id = {main_league_id_1})
          |  AND (division_level = {main_division_level_2}) AND (league_unit_id = {main_league_unit_id_3})
          |  AND (round = {main_round_4}) AND (cup_level = {main_cup_level_5}))
          |GROUP BY team_id
          |""".stripMargin
      )
    }
  )
