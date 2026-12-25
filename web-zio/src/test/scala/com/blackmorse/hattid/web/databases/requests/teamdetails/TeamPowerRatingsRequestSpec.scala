package com.blackmorse.hattid.web.databases.requests.teamdetails

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import com.blackmorse.hattid.web.models.web.{Asc, Desc, RestStatisticsParameters, Round, SortingDirection}
import zio.test.ZIOSpecDefault

object TeamPowerRatingsRequestSpec extends ZIOSpecDefault:
  def spec = suite("TeamPowerRatingsRequest")(
    test("Descending power ratings break ties in ranking order before pagination") {
      checkOrder(Desc, "power_rating desc, team_id asc")
    },
    test("Ascending power ratings reverse the tie-breaker too") {
      checkOrder(Asc, "power_rating asc, team_id desc")
    }
  )

  private def checkOrder(direction: SortingDirection, expectedOrder: String) =
    val parameters = RestStatisticsParameters(
      page = 25,
      pageSize = 25,
      sortBy = "power_rating",
      sortingDirection = direction,
      statsType = Round(6),
      season = 96
    )
    val sql = TeamPowerRatingsRequest
      .oneRoundBuilder(OrderingKeyPath(leagueId = Some(1000)), parameters, round = 6)
      .sqlWithParameters().sql

    sql.normalizeEqualTo(
      s"""
         |select league_id, team_id, team_name, league_unit_id, league_unit_name, power_rating
         |from hattrick.team_details
         |where ((season = {main_season_0}) and (league_id = {main_league_id_1}) and (round = {main_round_5}))
         |order by $expectedOrder
         |limit 625, 26
         |""".stripMargin)
