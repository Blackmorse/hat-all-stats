package com.blackmorse.hattid.web.databases.requests.playerstats.player

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object LatestPlayerSnapshotsRequestSpec extends ZIOSpecDefault:
  def spec = suite("LatestPlayerSnapshotsRequest")(
    test("reads the most recent record by season and round per player, across clubs") {
      val sql = LatestPlayerSnapshotsRequest.builder.sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |SELECT player_id, first_name, last_name, age * 112 + days as age_in_days,
          |  team_id, team_name, toString(dt) as observed_on, nationality
          |FROM hattrick.player_stats
          |WHERE ((player_id IN ({playerIds})))
          |ORDER BY season DESC, round DESC, time DESC, match_id DESC, team_id ASC
          |LIMIT 1 BY player_id
          |""".stripMargin
      )
    }
  )
