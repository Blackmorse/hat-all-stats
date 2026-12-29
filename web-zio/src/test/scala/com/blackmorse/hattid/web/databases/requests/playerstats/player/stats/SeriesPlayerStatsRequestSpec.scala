package com.blackmorse.hattid.web.databases.requests.playerstats.player.stats

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.OrderingKeyPath
import zio.test.*

object SeriesPlayerStatsRequestSpec extends ZIOSpecDefault:
  def spec = suite("SeriesPlayerStatsRequest")(
    test("totals league goals and cards by player and takes the best rating and highest salary") {
      val series = OrderingKeyPath(leagueId = Some(1), divisionLevel = Some(7), leagueUnitId = Some(38800))
      val sql = SeriesPlayerStatsRequest.builder(92, series).sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT player_id,
          |  argMax(trim(concat(first_name, ' ', last_name)), (round, time, match_id)) as player_name,
          |  argMax(team_id, (round, time, match_id)) as latest_team_id,
          |  argMax(team_name, (round, time, match_id)) as latest_team_name,
          |  sum(goals) as total_goals, maxIf(rating, played_minutes > 0) as best_rating,
          |  sum(red_cards) as total_red_cards, sum(yellow_cards) as total_yellow_cards, max(salary) as highest_salary
          |FROM hattrick.player_stats
          |WHERE ((season = {main_season_0}) AND (league_id = {main_league_id_1})
          |  AND (division_level = {main_division_level_2}) AND (league_unit_id = {main_league_unit_id_3})
          |  AND (cup_level = {main_cup_level_5}) AND (player_id > 0))
          |GROUP BY player_id
          |""".stripMargin
      )
    }
  )
