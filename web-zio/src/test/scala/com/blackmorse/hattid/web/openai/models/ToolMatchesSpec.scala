package com.blackmorse.hattid.web.openai.models

import chpp.commonmodels.{League, MatchType}
import chpp.matches.models.{AwayTeam, HomeTeam, Match, Matches, Team}
import chpp.teamdetails.models.LeagueLevelUnit
import com.blackmorse.hattid.web.openai.models.tools.GetMatchesRequest
import zio.test.Assertion.*
import zio.test.{test, *}

import java.text.SimpleDateFormat
import java.util.{Date, TimeZone}

object ToolMatchesSpec extends ZIOSpecDefault:
  private def date(s: String): Date = {
    val format = new SimpleDateFormat("yyyy-MM-dd HH:mm")
    format.setTimeZone(TimeZone.getTimeZone("CET"))
    format.parse(s)
  }

  private def chppMatch(id: Long, day: String, matchType: MatchType.Value, status: String,
                        opponent: String = "Opponent", cupLevel: Int = 0, cupLevelIndex: Int = 0): Match =
    Match(
      matchId = id,
      homeTeam = HomeTeam(1L, "My team", "My"),
      awayTeam = AwayTeam(100L + id, opponent, opponent),
      matchDate = date(s"$day 20:00"),
      sourceSystem = "Hattrick",
      matchType = matchType,
      matchContextId = 0,
      cupLevel = cupLevel,
      cupLevelIndex = cupLevelIndex,
      homeGoals = if (status == "FINISHED") Some(2) else None,
      awayGoals = if (status == "FINISHED") Some(1) else None,
      status = status)

  private val matches = Matches(isYouth = false, team = Team(
    teamId = 1L,
    teamName = "My team",
    shortTeamName = "My",
    league = League(1, "Sweden"),
    leagueLevelUnit = LeagueLevelUnit(1, "Allsvenskan", 1),
    matchList = Seq(
      chppMatch(1, "2026-01-03", MatchType.LEAGUE_MATCH, "FINISHED"),
      chppMatch(2, "2026-01-06", MatchType.CUP_MATCH, "FINISHED", cupLevel = 2, cupLevelIndex = 3),
      chppMatch(3, "2026-01-08", MatchType.FRIENDLY_CUP, "FINISHED"),
      chppMatch(4, "2026-01-10", MatchType.LEAGUE_MATCH, "FINISHED"),
      chppMatch(5, "2026-01-24", MatchType.LEAGUE_MATCH, "UPCOMING", opponent = "Rivals"),
      chppMatch(6, "2026-01-13", MatchType.CUP_MATCH, "UPCOMING", cupLevel = 1, cupLevelIndex = 1),
      chppMatch(7, "2026-01-17", MatchType.LEAGUE_MATCH, "UPCOMING"),
    )))

  private val now = date("2026-01-11 12:00")

  private def run(matchTypes: Option[Seq[String]], status: String, limit: Option[Int]) =
    ToolMatches.fromChpp(matches, GetMatchesRequest(1L, matchTypes, status, limit), now)

  private def ids(result: Either[String, ToolMatches]) = result.map(_.matches.map(_.matchId))

  def spec = suite("ToolMatchesSpec")(
    test("all types and statuses: upcoming soonest first, then played newest first") {
      val result = run(None, "all", None)
      assert(ids(result))(isRight(equalTo(Seq(6L, 7L, 5L, 4L, 3L, 2L, 1L)))) &&
        assert(result.map(_.currentTime))(isRight(equalTo("2026-01-11 12:00")))
    },
    test("the next match is the soonest upcoming of any type") {
      val result = run(None, "upcoming", Some(1))
      assert(result.map(_.matches))(isRight(equalTo(Seq(ToolMatch(
        matchId = 6L,
        date = "2026-01-13 20:00",
        matchType = "cup",
        status = "upcoming",
        homeTeamId = 1L,
        homeTeamName = "My team",
        awayTeamId = 106L,
        awayTeamName = "Opponent",
        homeGoals = None,
        awayGoals = None,
        cup = Some("national cup"))))))
    },
    test("match types filter, merged CHPP types and played limit") {
      assert(ids(run(Some(Seq("league")), "upcoming", None)))(isRight(equalTo(Seq(7L, 5L)))) &&
        assert(ids(run(Some(Seq("cup", "friendly")), "played", None)))(isRight(equalTo(Seq(3L, 2L)))) &&
        assert(ids(run(Some(Seq()), "played", Some(2))))(isRight(equalTo(Seq(4L, 3L)))) &&
        assert(run(Some(Seq("cup")), "played", None).map(_.matches.map(_.cup)))(isRight(equalTo(Seq(Some("sapphire challenger cup")))))
    },
    test("played matches carry the score, friendly cup rules count as friendly") {
      val result = run(Some(Seq("friendly")), "played", None).map(_.matches.head)
      assert(result.map(m => (m.matchType, m.status, m.homeGoals, m.awayGoals)))(isRight(equalTo(("friendly", "played", Some(2), Some(1)))))
    },
    test("invalid arguments are reported to the model") {
      assert(run(Some(Seq("league", "hockey")), "all", None))(isLeft(containsString("hockey"))) &&
        assert(run(None, "soon", None))(isLeft(containsString("soon"))) &&
        assert(run(None, "all", Some(0)))(isLeft(anything))
    }
  )
