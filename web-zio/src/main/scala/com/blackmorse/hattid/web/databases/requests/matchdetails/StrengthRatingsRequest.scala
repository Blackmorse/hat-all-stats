package com.blackmorse.hattid.web.databases.requests.matchdetails

import anorm.RowParser
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.team.RoundStrengthRatings
import sqlbuilder.{NestedSelect, Select, SqlBuilder}

object StrengthRatingsRequest extends ClickhouseRequest[RoundStrengthRatings] {
  override val rowParser: RowParser[RoundStrengthRatings] = RoundStrengthRatings.mapper

  def builder(season: Int, leagueId: Int, divisionLevel: Int, seriesId: Option[Long]): SqlBuilder = {
    import SqlBuilder.implicits.*

    // Count each match once per team, including when the loader has stored it more than once.
    val matches = NestedSelect(
      "round",
      "team_id",
      "avg((rating_left_att + rating_mid_att + rating_right_att) / 3)" `as` "attack",
      "avg((rating_left_def + rating_mid_def + rating_right_def) / 3)" `as` "defense",
      "avg(rating_midfield)" `as` "midfield"
    )
      .from("hattrick.match_details")
      .where
      .season(season)
      .leagueId(leagueId)
      .divisionLevel(divisionLevel)
      .leagueUnitId(seriesId)
      .isLeagueMatch
      .groupBy("round", "team_id", "match_id")

    val team = if (seriesId.isDefined) "team_id" else "toUInt64(0) as team_id"
    val grouping = if (seriesId.isDefined) Seq("round", "team_id") else Seq("round")
    Select(
      "round",
      team,
      // Walkovers can have no sector ratings. Keep their round, but exclude them from the averages.
      "countIf(attack > 0 OR defense > 0 OR midfield > 0)" `as` "match_count",
      "sum(attack)" `as` "attack_total",
      "sum(defense)" `as` "defense_total",
      "sum(midfield)" `as` "midfield_total"
    )
      .from(matches)
      .groupBy(grouping*)
  }

  def execute(season: Int, leagueId: Int, divisionLevel: Int, seriesId: Option[Long]): DBIO[List[RoundStrengthRatings]] =
    wrapErrors {
      RestClickhouseDAO.executeZIO(builder(season, leagueId, divisionLevel, seriesId).sqlWithParameters().build, rowParser)
    }
}
