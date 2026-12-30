package com.blackmorse.hattid.web.databases.requests.matchdetails

import com.blackmorse.hattid.web.StringExt
import zio.test.*

object StrengthRatingsRequestSpec extends ZIOSpecDefault:
  private val profileFields = """
    |avgOrNull(attack) as season_attack, avgOrNull(defense) as season_defense, avgOrNull(midfield) as season_midfield,
    |avgOrNullIf(attack, round = {requested_round}) as latest_attack,
    |avgOrNullIf(defense, round = {requested_round}) as latest_defense,
    |avgOrNullIf(midfield, round = {requested_round}) as latest_midfield
    |""".stripMargin.trim

  private val matchRatings = """
    |SELECT round, side.1 as rated_team_id, avg(side.2) as attack, avg(side.3) as defense, avg(side.4) as midfield
    |FROM hattrick.match_details ARRAY JOIN [
    |  (team_id,
    |   (rating_left_att + rating_mid_att + rating_right_att) / 3,
    |   (rating_left_def + rating_mid_def + rating_right_def) / 3,
    |   rating_midfield),
    |  (opposite_team_id,
    |   (opposite_rating_left_att + opposite_rating_mid_att + opposite_rating_right_att) / 3,
    |   (opposite_rating_left_def + opposite_rating_mid_def + opposite_rating_right_def) / 3,
    |   opposite_rating_midfield)
    |] AS side
    |""".stripMargin

  def spec = suite("StrengthRatingsRequest")(
    test("computes only the two cached division profiles, counting both sides once per match") {
      val sql = DivisionStrengthRatingsRequest.builder(96, 85, 4, 7).sqlWithParameters().sql
      sql.normalizeEqualTo(
        s"""
           |SELECT $profileFields
           |FROM ($matchRatings
           |  WHERE ((season = {nested_req_season_0}) AND (league_id = {nested_req_league_id_1})
           |    AND (division_level = {nested_req_division_level_2}) AND (cup_level = {nested_req_cup_level_4})
           |    AND (round <= {nested_req_round_5}))
           |  GROUP BY round, league_unit_id, match_id, rated_team_id)
           |WHERE ((attack > 0 OR defense > 0 OR midfield > 0))
           |""".stripMargin
      )
    },
    test("restricts the uncached club, leader and series profiles to one series") {
      val sql = StrengthRatingsRequest.builder(96, 85, 4, 7, 203568L).sqlWithParameters().sql
      sql.normalizeEqualTo(
        s"""
           |SELECT arrayJoin(arrayFilter(label -> label != '', [
           |  'series',
           |  if(rated_team_id = {club_id}, 'club', ''),
           |  if(rated_team_id = {leader_id}, 'leader', '')
           |])) as comparison, $profileFields
           |FROM ($matchRatings
           |  WHERE ((season = {nested_req_season_0}) AND (league_id = {nested_req_league_id_1})
           |    AND (division_level = {nested_req_division_level_2}) AND (league_unit_id = {nested_req_league_unit_id_3})
           |    AND (cup_level = {nested_req_cup_level_4}) AND (round <= {nested_req_round_5}))
           |  GROUP BY round, match_id, rated_team_id)
           |WHERE ((attack > 0 OR defense > 0 OR midfield > 0))
           |GROUP BY comparison
           |""".stripMargin
      )
    }
  )
