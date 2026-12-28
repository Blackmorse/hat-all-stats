package com.blackmorse.hattid.web.databases.requests.playerstats.team

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import zio.test.*

object ClubDreamTeamRequestSpec extends ZIOSpecDefault:
  def spec = suite("ClubDreamTeamRequest")(
    test("ranks candidates by club-wide totals or positional peak rating, keeping nine per position and category") {
      val sql = ClubDreamTeamRequest.builder(2459855).sqlWithParameters().sql
      val role = ClickhouseRequest.roleIdCase("role_id")

      sql.normalizeEqualTo(
        s"""
           |SELECT player_id, role, best_match.1 as rating, best_match.2 as rating_end_of_match,
           |  best_match.3 as first_name, best_match.4 as last_name, best_match.5 as nationality,
           |  best_match.6 as team_id, best_match.7 as team_name, best_match.8 as league_id,
           |  best_match.9 as league_unit_id, best_match.10 as league_unit_name, best_match.11 as round,
           |  arrayJoin([
           |    ('performers', toUInt64(best_match.1)),
           |    ('goalMachines', goals_scored),
           |    ('legends', appearances)
           |  ]) as ranking, ranking.1 as category, ranking.2 as value
           |FROM (
           |  SELECT player_id, $role as role,
           |    uniqExactMerge(uniqExactState(match_id)) OVER (PARTITION BY player_id) as appearances,
           |    sum(sum(goals)) OVER (PARTITION BY player_id) as goals_scored,
           |    argMax((rating, rating_end_of_match, first_name, last_name, nationality, team_id,
           |      team_name, league_id, league_unit_id, league_unit_name, round),
           |      (rating, rating_end_of_match, time, match_id)) as best_match
           |  FROM hattrick.player_stats
           |  WHERE ((team_id = {nested_req_team_id_0}) AND (played_minutes > 0))
           |  GROUP BY player_id, role
           |)
           |WHERE ((role != 0))
           |ORDER BY value DESC, rating DESC, rating_end_of_match DESC, player_id ASC
           |LIMIT 9 BY category, role
           |""".stripMargin
      )
    }
  )
