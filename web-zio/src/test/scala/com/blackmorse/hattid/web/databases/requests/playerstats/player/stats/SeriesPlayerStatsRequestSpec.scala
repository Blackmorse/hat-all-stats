package com.blackmorse.hattid.web.databases.requests.playerstats.player.stats

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import sqlbuilder.IntParameter
import zio.test.{ZIOSpecDefault, assertTrue}

object SeriesPlayerStatsRequestSpec extends ZIOSpecDefault:
  private val series = OrderingKeyPath(leagueId = Some(1), divisionLevel = Some(7), leagueUnitId = Some(38800))

  private def expectedSql(roundCondition: String): String =
    s"""
       |SELECT player_id,
       |  argMax(trim(concat(first_name, ' ', last_name)), (round, time, match_id)) as player_name,
       |  argMax(team_id, (round, time, match_id)) as latest_team_id,
       |  argMax(team_name, (round, time, match_id)) as latest_team_name,
       |  sum(goals) as total_goals, maxIf(rating, played_minutes > 0) as best_rating,
       |  sum(red_cards) as total_red_cards, sum(yellow_cards) as total_yellow_cards, max(salary) as highest_salary
       |FROM hattrick.player_stats
       |WHERE ((season = {main_season_0}) AND (league_id = {main_league_id_1})
       |  AND (division_level = {main_division_level_2}) AND (league_unit_id = {main_league_unit_id_3})
       |  AND (cup_level = {main_cup_level_5}) AND (player_id > 0)$roundCondition)
       |GROUP BY player_id
       |""".stripMargin

  def spec = suite("SeriesPlayerStatsRequest")(
    test("season rankings aggregate the full series season") {
      SeriesPlayerStatsRequest.builder(92, series).sqlWithParameters().sql.normalizeEqualTo(expectedSql(""))
    },
    test("round rankings aggregate only the requested round in that series season") {
      val requestedRound = 14
      val request = SeriesPlayerStatsRequest.builder(92, series, Some(requestedRound)).sqlWithParameters()
      val boundRound = request.parameters.collectFirst { case round: IntParameter if round.name == "round" => round.value }.flatten
      request.sql.normalizeEqualTo(expectedSql(" AND (round = {main_round_6})"))
        .map(_ && assertTrue(boundRound.contains(requestedRound)))
    }
  )
