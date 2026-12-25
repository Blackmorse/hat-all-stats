package com.blackmorse.hattid.web.databases.requests.teamdetails

import anorm.RowParser
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.implicits.ClauseEntryExtended
import com.blackmorse.hattid.web.databases.requests.model.team.TeamPowerRating
import com.blackmorse.hattid.web.databases.requests.{ClickhouseStatisticsRequest, OrderingKeyPath}
import com.blackmorse.hattid.web.models.web.{RestStatisticsParameters, Round}
import sqlbuilder.{Select, SqlBuilder, functions}

object TeamPowerRatingsRequest extends ClickhouseStatisticsRequest[TeamPowerRating] {
  override val sortingColumns: Seq[String] = Seq("power_rating")
  override val rowParser: RowParser[TeamPowerRating] = TeamPowerRating.mapper

  override def oneRoundBuilder(orderingKeyPath: OrderingKeyPath,
                               parameters: RestStatisticsParameters,
                               round: Int): SqlBuilder = {
    import SqlBuilder.implicits._
    Select(
        "league_id",
        "team_id",
        "team_name",
        "league_unit_id",
        "league_unit_name",
        "power_rating"
      )
      .from("hattrick.team_details")
      .where
        .season(parameters.season)
        .orderingKeyPath(orderingKeyPath)
        .round(parameters.statsType.asInstanceOf[Round].round)
      .orderBy(
        parameters.sortBy.to(parameters.sortingDirection.toSql),
        "team_id".asc) // Match the tie-breaker used for stored ranking positions.
      .limit(page = parameters.page, pageSize = parameters.pageSize)
  }

  override def aggregateBuilder(orderingKeyPath: OrderingKeyPath,
                                parameters: RestStatisticsParameters,
                                aggregateFunction: functions.func): SqlBuilder =
    throw new UnsupportedOperationException("No aggregation allowed for TeamPowerRatings")
}
