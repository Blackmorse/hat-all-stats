package com.blackmorse.hattid.web.openai.models

import com.blackmorse.hattid.web.databases.requests.model.openai.{MatchPlayer, SectorRatings, TeamRecentMatch, TeamSetup}
import zio.test.Assertion.*
import zio.test.{test, *}

import java.text.SimpleDateFormat
import java.util.TimeZone

object ToolLineupsSpec extends ZIOSpecDefault:
  private val format = {
    val f = new SimpleDateFormat("yyyy-MM-dd HH:mm")
    f.setTimeZone(TimeZone.getTimeZone("CET"))
    f
  }

  private val recentMatch = TeamRecentMatch(
    season = 96, leagueId = 1, matchId = 10L, time = format.parse("2026-12-16 18:00"), round = 6,
    cupLevel = 2, cupLevelIndex = 3, teamName = "My team", isHomeMatch = false,
    opponentId = 2L, opponentName = "Rivals", goals = 2, opponentGoals = 1,
    team = TeamSetup("3-5-2", 2, 7, SectorRatings(61, 1, 2, 5, 40, 41, 42, 0, 80)),
    opponent = TeamSetup("4-4-2", 9, 3, SectorRatings(1, 1, 1, 1, 1, 1, 1, 1, 1)))

  private def player(id: Long, roleId: Int, minutes: Int, starting: Boolean, leftMinute: Int = -1, injury: Int = -1) =
    MatchPlayer(matchId = 10L, playerId = id, firstName = "First", lastName = s"Last$id", roleId = roleId,
      playedMinutes = minutes, rating = 45, ratingEndOfMatch = 40, injuryLevel = injury, yellowCards = 0,
      redCards = 0, goals = 0, leftMinute = leftMinute, startingLineup = starting)

  def spec = suite("ToolLineupsSpec")(
    test("converts ratings, tactics, cups and splits starters and substitutes") {
      val players = Seq(
        player(1, 112, 93, starting = true),
        player(2, 100, 93, starting = true),
        player(3, 106, 60, starting = true, leftMinute = 60, injury = 0),
        player(4, 106, 33, starting = false, leftMinute = 0),
        player(5, 111, 10, starting = false, leftMinute = 0))
      val result = ToolLineups.fromRows(1L, Seq(recentMatch), players)
      val m = result.matches.head

      assert(result.teamName)(isSome(equalTo("My team"))) &&
        assert((m.date, m.matchType, m.home, m.goals, m.opponentGoals))(equalTo(("2026-12-16 18:00", "sapphire challenger cup", false, 2, 1))) &&
        assert(m.setup)(equalTo(ToolTeamSetup("3-5-2", "counter-attacks", 7,
          ToolSectorRatings(16.0, 1.0, 1.25, 2.0, 10.75, 11.0, 11.25, 0.0, 20.75)))) &&
        assert(m.opponentSetup.tactic)(equalTo("tactic 9")) &&
        assert(m.startingLineup.map(p => (p.playerId, p.position)))(equalTo(Seq(
          (2L, "keeper"), (3L, "right winger"), (1L, "central forward")))) &&
        assert(m.startingLineup.map(_.leftAtMinute))(equalTo(Seq(None, Some(60), None))) &&
        assert(m.startingLineup.map(_.injured))(equalTo(Seq(false, true, false))) &&
        assert(m.substitutes.map(p => (p.playerId, p.minutes, p.leftAtMinute)))(equalTo(Seq((4L, 33, None), (5L, 10, None)))) &&
        assert(m.startingLineup.head.stars)(equalTo(4.5))
    } +
      test("no matches") {
        assert(ToolLineups.fromRows(1L, Seq(), Seq()))(equalTo(ToolLineups(1L, None, Seq())))
      }
  )
