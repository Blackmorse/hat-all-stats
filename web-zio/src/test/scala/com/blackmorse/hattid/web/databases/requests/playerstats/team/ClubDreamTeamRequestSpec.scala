package com.blackmorse.hattid.web.databases.requests.playerstats.team

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.models.web.teams.ClubDreamTeamType
import com.blackmorse.hattid.web.models.web.teams.ClubDreamTeamType.*
import zio.test.*

object ClubDreamTeamRequestSpec extends ZIOSpecDefault:
  private def rankingQuery(dreamTeamType: ClubDreamTeamType, rankingFields: String, tieBreaker: String) =
    val sql = ClubDreamTeamRequest.builder(2052976, dreamTeamType).sqlWithParameters().sql
    val role = ClickhouseRequest.roleIdCase("role_id")

    sql.normalizeEqualTo(
      s"""
         |SELECT player_id, anyHeavy($role AS role_inner) as role,
         |  anyHeavy(first_name) as first_name, anyHeavy(last_name) as last_name,
         |  anyHeavy(nationality) as nationality, $rankingFields
         |FROM hattrick.player_stats
         |WHERE ((team_id = {main_team_id_0}) AND (played_minutes > 0) AND (role_inner != 0))
         |GROUP BY player_id
         |ORDER BY value DESC, $tieBreaker DESC, player_id ASC
         |LIMIT 5 BY role
         |""".stripMargin
    )

  def spec = suite("ClubDreamTeamRequest")(
    test("Performers ranks by peak rating") {
      rankingQuery(Performers,
        "max((player_stats.rating, rating_end_of_match, match_id)) as max_value, max_value.1 as rating, rating as value",
        "max_value.2")
    },
    test("Goal Machines ranks by summed goals with rating as a tie-breaker") {
      rankingQuery(GoalMachines, "max(rating) as rating, sum(goals) as value", "rating")
    },
    test("Legends ranks by distinct matches with rating as a tie-breaker") {
      rankingQuery(Legends, "max(rating) as rating, uniqExact(match_id) as value", "rating")
    }
  )
