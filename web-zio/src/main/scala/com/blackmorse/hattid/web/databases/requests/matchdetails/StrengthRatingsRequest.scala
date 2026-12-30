package com.blackmorse.hattid.web.databases.requests.matchdetails

import anorm.{RowParser, ~}
import anorm.SqlParser.get
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.team.StrengthRatingProfiles
import sqlbuilder.{Field, NestedSelect, Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

private object StrengthRatingsSql {
  def teamMatches(season: Int, leagueId: Int, divisionLevel: Int, round: Int, seriesId: Option[Long]): SqlBuilder = {
    val grouping = if (seriesId.isDefined) Seq("round", "match_id", "rated_team_id")
                   else Seq("round", "league_unit_id", "match_id", "rated_team_id")

    // Expand both sides, then collapse mirrored rows and duplicate loads to one appearance per team.
    NestedSelect(
      "round",
      "side.1" `as` "rated_team_id",
      "avg(side.2)" `as` "attack",
      "avg(side.3)" `as` "defense",
      "avg(side.4)" `as` "midfield"
    )
      .from(
        """hattrick.match_details ARRAY JOIN [
          |  (team_id,
          |   (rating_left_att + rating_mid_att + rating_right_att) / 3,
          |   (rating_left_def + rating_mid_def + rating_right_def) / 3,
          |   rating_midfield),
          |  (opposite_team_id,
          |   (opposite_rating_left_att + opposite_rating_mid_att + opposite_rating_right_att) / 3,
          |   (opposite_rating_left_def + opposite_rating_mid_def + opposite_rating_right_def) / 3,
          |   opposite_rating_midfield)
          |] AS side""".stripMargin)
      .where.season(season).leagueId(leagueId).divisionLevel(divisionLevel).leagueUnitId(seriesId)
      .isLeagueMatch.round.lessEqual(round)
      .groupBy(grouping*)
  }

  def profileFields: Seq[Field] = Seq(
    "avgOrNull(attack)" `as` "season_attack",
    "avgOrNull(defense)" `as` "season_defense",
    "avgOrNull(midfield)" `as` "season_midfield",
    "avgOrNullIf(attack, round = {requested_round})" `as` "latest_attack",
    "avgOrNullIf(defense, round = {requested_round})" `as` "latest_defense",
    "avgOrNullIf(midfield, round = {requested_round})" `as` "latest_midfield"
  )

  // Walkovers without sector ratings don't contribute to the averages.
  val hasRatings: String = "attack > 0 OR defense > 0 OR midfield > 0"
}

object StrengthRatingsRequest extends ClickhouseRequest[(String, StrengthRatingProfiles)] {
  override val rowParser: RowParser[(String, StrengthRatingProfiles)] =
    (get[String]("comparison") ~ StrengthRatingProfiles.mapper).map { case comparison ~ profiles =>
      comparison -> profiles
    }

  def builder(season: Int, leagueId: Int, divisionLevel: Int, round: Int, seriesId: Long): SqlBuilder = {
    val comparison =
      """arrayJoin(arrayFilter(label -> label != '', [
        |  'series',
        |  if(rated_team_id = {club_id}, 'club', ''),
        |  if(rated_team_id = {leader_id}, 'leader', '')
        |]))""".stripMargin `as` "comparison"

    Select((comparison +: StrengthRatingsSql.profileFields)*)
      .from(StrengthRatingsSql.teamMatches(season, leagueId, divisionLevel, round, Some(seriesId)))
      .where.and(StrengthRatingsSql.hasRatings)
      .groupBy("comparison")
  }

  def execute(season: Int, leagueId: Int, divisionLevel: Int, round: Int, seriesId: Long,
              clubId: Long, leaderId: Option[Long]): DBIO[Map[String, StrengthRatingProfiles]] = {
    val query = builder(season, leagueId, divisionLevel, round, seriesId).sqlWithParameters().build
      .on("requested_round" -> round, "club_id" -> clubId, "leader_id" -> leaderId)
    wrapErrors(RestClickhouseDAO.executeZIO(query, rowParser)).map(_.toMap)
  }
}

object DivisionStrengthRatingsRequest extends ClickhouseRequest[StrengthRatingProfiles] {
  override val rowParser: RowParser[StrengthRatingProfiles] = StrengthRatingProfiles.mapper

  def builder(season: Int, leagueId: Int, divisionLevel: Int, round: Int): SqlBuilder =
    Select(StrengthRatingsSql.profileFields*)
      .from(StrengthRatingsSql.teamMatches(season, leagueId, divisionLevel, round, None))
      .where.and(StrengthRatingsSql.hasRatings)

  def execute(season: Int, leagueId: Int, divisionLevel: Int, round: Int): DBIO[StrengthRatingProfiles] = {
    val query = builder(season, leagueId, divisionLevel, round).sqlWithParameters().build
      .on("requested_round" -> round)
    wrapErrorsOpt(RestClickhouseDAO.executeSingleOptZIO(query, rowParser)).map(_.getOrElse(StrengthRatingProfiles.empty))
  }
}
