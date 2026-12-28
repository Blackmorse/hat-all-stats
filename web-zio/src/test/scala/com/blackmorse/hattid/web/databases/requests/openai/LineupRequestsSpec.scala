package com.blackmorse.hattid.web.databases.requests.openai

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.model.openai.{SectorRatings, TeamRecentMatch, TeamSetup}
import sqlbuilder.{LongParameter, ValueParameter}
import zio.*
import zio.test.Assertion.*
import zio.test.{test, *}

import java.util.Date

object LineupRequestsSpec extends ZIOSpecDefault:
  private val noDb: ZLayer[Any, Nothing, ClickhousePool] =
    ZLayer.scoped(ZPool.make(ZIO.dieMessage("DB must not be used"), 0 to 1, 1.minute))

  private val setup = TeamSetup("4-4-2", 0, 5, SectorRatings(1, 2, 3, 4, 5, 6, 7, 8, 9))

  private def recentMatch(season: Int, leagueId: Int, matchId: Long) =
    TeamRecentMatch(season, leagueId, matchId, new Date(0), 1, 0, 0, "Team", isHomeMatch = true, 2L, "Opponent", 1, 0,
      setup, setup)

  private def valueParameters(parameters: Seq[sqlbuilder.Parameter]) =
    parameters.collect { case p: ValueParameter[?] if p.value.isDefined => p }

  def spec = suite("LineupRequestsSpec")(
    test("recent matches of a team, newest first, with the team id as a parameter") {
      val sqlParameters = TeamRecentMatchesRequest.builder(123L, 5).sqlWithParameters()
      val parameters = valueParameters(sqlParameters.parameters.toSeq)
      for {
        sqlCheck <- sqlParameters.sql.normalizeEqualTo(
          """
            |select season, league_id, match_id, time, round, cup_level, cup_level_index, team_name, is_home_match,
            | opposite_team_id, opposite_team_name, goals, enemy_goals,
            | formation, tactic_type, tactic_skill, rating_midfield, rating_right_def, rating_mid_def, rating_left_def,
            | rating_right_att, rating_mid_att, rating_left_att, rating_indirect_set_pieces_def, rating_indirect_set_pieces_att,
            | opposite_formation, opposite_tactic_type, opposite_tactic_skill, opposite_rating_midfield,
            | opposite_rating_right_def, opposite_rating_mid_def, opposite_rating_left_def, opposite_rating_right_att,
            | opposite_rating_mid_att, opposite_rating_left_att, opposite_rating_indirect_set_pieces_def,
            | opposite_rating_indirect_set_pieces_att
            | from hattrick.match_details
            | where ((team_id = {main_team_id_0}) and (dt >= today() - 150))
            | order by time desc
            | limit 5""".stripMargin)
      } yield sqlCheck &&
        assert(parameters.map(p => (p.isInstanceOf[LongParameter], p.value)))(equalTo(Seq((true, Some(123L)))))
    } +
      test("players of the matches, filtered by the sorting key of player_stats") {
        val matches = Seq(recentMatch(96, 1, 10L), recentMatch(96, 1, 11L), recentMatch(95, 1, 12L))
        val sqlParameters = MatchPlayersRequest.builder(123L, matches).sqlWithParameters()
        for {
          sqlCheck <- sqlParameters.sql.normalizeEqualTo(
            """
              |select match_id, player_id, first_name, last_name, role_id, played_minutes, rating, rating_end_of_match,
              | injury_level, yellow_cards, red_cards, goals, left_minute, starting_lineup
              | from hattrick.player_stats
              | where ((season in (96, 95)) and (league_id in (1)) and (team_id = {main_team_id_0})
              |  and (match_id in (10, 11, 12)) and (played_minutes >= {main_played_minutes_1}))
              | order by match_id asc""".stripMargin)
        } yield sqlCheck &&
          assert(valueParameters(sqlParameters.parameters.toSeq).map(_.value))(equalTo(Seq(Some(123L), Some(1))))
      } +
      test("no matches means no players query") {
        for {
          players <- MatchPlayersRequest.execute(123L, Seq()).provideLayer(noDb)
        } yield assert(players)(isEmpty)
      }
  )
