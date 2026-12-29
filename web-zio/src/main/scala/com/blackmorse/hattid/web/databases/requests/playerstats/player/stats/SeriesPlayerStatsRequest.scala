package com.blackmorse.hattid.web.databases.requests.playerstats.player.stats

import anorm.SqlParser.get
import anorm.{RowParser, ~}
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.implicits.*
import com.blackmorse.hattid.web.databases.requests.model.player.SeriesPlayerStats
import com.blackmorse.hattid.web.databases.requests.{ClickhouseRequest, OrderingKeyPath}
import sqlbuilder.{Select, SqlBuilder}
import sqlbuilder.SqlBuilder.implicits.*

object SeriesPlayerStatsRequest extends ClickhouseRequest[SeriesPlayerStats]:
  override val rowParser: RowParser[SeriesPlayerStats] =
    (get[Long]("player_id") ~ get[String]("player_name") ~ get[Long]("latest_team_id") ~
      get[String]("latest_team_name") ~ get[Int]("total_goals") ~ get[Int]("best_rating") ~
      get[Int]("total_red_cards") ~ get[Int]("total_yellow_cards") ~ get[Long]("highest_salary"))
      .map { case id ~ name ~ teamId ~ teamName ~ goals ~ rating ~ reds ~ yellows ~ salary =>
        SeriesPlayerStats(id, name, teamId, teamName, goals, rating, reds, yellows, salary)
      }

  def builder(season: Int, series: OrderingKeyPath, round: Option[Int] = None): SqlBuilder =
    val scope = Select(
      "player_id",
      "argMax(trim(concat(first_name, ' ', last_name)), (round, time, match_id))" `as` "player_name",
      "argMax(team_id, (round, time, match_id))" `as` "latest_team_id",
      "argMax(team_name, (round, time, match_id))" `as` "latest_team_name",
      "sum(goals)" `as` "total_goals",
      "maxIf(rating, played_minutes > 0)" `as` "best_rating",
      "sum(red_cards)" `as` "total_red_cards",
      "sum(yellow_cards)" `as` "total_yellow_cards",
      "max(salary)" `as` "highest_salary"
    ).from("hattrick.player_stats")
      .where.season(season)
      .orderingKeyPath(series)
      .isLeagueMatch
      .and("player_id > 0")
    round.foreach(value => scope.round(value))
    scope.groupBy("player_id")

  def execute(season: Int, series: OrderingKeyPath, round: Option[Int] = None): DBIO[List[SeriesPlayerStats]] =
    wrapErrors(RestClickhouseDAO.executeZIO(builder(season, series, round).sqlWithParameters().build, rowParser))
