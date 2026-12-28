package com.blackmorse.hattid.web.databases.requests.playerstats.player

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object LatestPlayerSnapshotsRequestSpec extends ZIOSpecDefault:
  def spec = suite("LatestPlayerSnapshotsRequest")(
    test("reads the most recent dated record per player, across clubs") {
      val sql = LatestPlayerSnapshotsRequest.builder.sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT player_id, first_name, last_name, age * 112 + days as age_in_days,
          |  team_id, team_name, toString(dt) as observed_on, nationality,
          |  league_id, division_level, league_unit_id, league_unit_name, season, round, salary, tsi, injury_level
          |FROM hattrick.player_stats
          |WHERE ((player_id IN ({playerIds})))
          |ORDER BY season DESC, time DESC, round DESC, match_id DESC, team_id ASC
          |LIMIT 1 BY player_id
          |""".stripMargin
      )
    }
  )
