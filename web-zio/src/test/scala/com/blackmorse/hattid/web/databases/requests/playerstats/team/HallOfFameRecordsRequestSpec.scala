package com.blackmorse.hattid.web.databases.requests.playerstats.team

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import zio.test.*

object HallOfFameRecordsRequestSpec extends ZIOSpecDefault:
  def spec = suite("HallOfFameRecordsRequest")(
    test("finds one winner per category across all seasons, excluding unused substitutes") {
      val sql = HallOfFameRecordsRequest.builder(2459855).sqlWithParameters().sql
      val role = ClickhouseRequest.roleIdCase("role_id")

      sql.normalizeEqualTo(
        s"""
          |SELECT player_id, arrayJoin([
          |  ('legend', appearances, toUInt64(0), '', primary_role),
          |  ('goalMachine', goals_scored, toUInt64(0), '', primary_role),
          |  ('starPerformer', toUInt64(best_rating), best_match.1, best_match.2, best_match.3)
          |]) as record, record.1 as category, record.2 as value, record.3 as record_match_id,
          |  record.4 as record_match_date, record.5 as record_role
          |FROM (
          |  SELECT player_id, uniqExact(match_id) as appearances, sum(goals) as goals_scored,
          |    max(rating) as best_rating, arrayFirst(role -> role != 0, topK(7)($role)) as primary_role,
          |    argMax((match_id, toString(dt), $role), (rating, time, match_id)) as best_match
          |  FROM hattrick.player_stats
          |  WHERE ((team_id = {nested_req_team_id_0}) AND (played_minutes > 0))
          |  GROUP BY player_id
          |)
          |ORDER BY value DESC, player_id ASC
          |LIMIT 1 BY category
          |""".stripMargin
      )
    }
  )
