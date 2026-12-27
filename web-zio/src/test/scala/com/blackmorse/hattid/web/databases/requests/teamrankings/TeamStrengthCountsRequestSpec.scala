package com.blackmorse.hattid.web.databases.requests.teamrankings

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object TeamStrengthCountsRequestSpec extends ZIOSpecDefault:
  def spec = suite("TeamStrengthCountsRequest")(
    test("counts distinct clubs with recorded data in the country and each division for the same round") {
      val sql = TeamStrengthCountsRequest.builder(1, 96, 5).sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT toInt32(if(rank_type = 'league_id', 0, division_level)) as scope_division,
          |uniqExact(team_id) as match_count, uniqExactIf(team_id, tsi > 0) as tsi_count,
          |uniqExactIf(team_id, rating > 0) as rating_count, uniqExactIf(team_id, power_rating > 0) as power_rating_count
          |FROM hattrick.team_rankings
          |WHERE ((league_id = {main_league_id_0}) AND (season = {main_season_1}) AND (round = {main_round_2}))
          |GROUP BY scope_division
          |""".stripMargin
      )
    }
  )
