package com.blackmorse.hattid.web.databases.requests.teamdetails

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object FoundingCountsRequestSpec extends ZIOSpecDefault:
  def spec = suite("FoundingCountsRequest")(
    test("counts unique clubs and excludes same-day ties from the younger cohort") {
      val sql = FoundingCountsRequest.builder(1, 92, 5, 18000, None).sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT uniqExact(team_id) as team_count, uniqExactIf(team_id, founded_date > toDate(18000)) as younger_count
          |FROM hattrick.team_details
          |WHERE ((league_id = {main_league_id_0}) AND (season = {main_season_1}) AND (round = {main_round_2}))
          |""".stripMargin
      )
    },
    test("restricts both counts to the recorded division when provided") {
      val sql = FoundingCountsRequest.builder(1, 92, 5, 18000, Some(4)).sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT uniqExact(team_id) as team_count, uniqExactIf(team_id, founded_date > toDate(18000)) as younger_count
          |FROM hattrick.team_details
          |WHERE ((league_id = {main_league_id_0}) AND (season = {main_season_1}) AND
          |  (round = {main_round_2}) AND (division_level = {main_division_level_3}))
          |""".stripMargin
      )
    }
  )
