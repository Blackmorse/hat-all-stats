package com.blackmorse.hattid.web.routes

import com.blackmorse.hattid.web.databases.requests.model.Roles
import zio.http.QueryParams

private[web] object RequestLogQuery {
  private val integers = Seq(
    "awayTeamId", "divisionLevel", "firstMatchId", "firstTeamId", "foundedDate",
    "fromSeason", "homeTeamId", "id", "leagueId", "matchId", "maxAge", "minAge",
    "nationality", "page", "pageSize", "round", "season", "secondMatchId",
    "secondTeamId", "statRoundNumber", "teamId", "teamId1", "teamId2", "toSeason",
    "weeksNumber"
  )
  private val booleans = Seq(
    "considerSetPiecesLevels", "considerTacticSkill", "considerTacticType",
    "excludeZeroTsi", "oneTeamPerUnit", "playedInLastMatch"
  )
  private val choices = Seq(
    "period" -> Set("round", "season", "weeks"),
    "role" -> (Roles.reverseMapping.keySet - ""),
    "sortBy" -> Set(
      "abs_goals_difference", "age", "attack", "defense", "draw", "founded_date", "games",
      "goal_rate", "goals_against", "goals_difference", "goals_for", "hatstats", "injury",
      "injury_count", "loddar_stats", "lost", "midfield", "players_count", "points",
      "power_rating", "rating", "rating_end_of_match", "salary_per_tsi", "sold_total",
      "sum_salary", "team_tsi", "won"
    ),
    "sortDirection" -> Set("asc", "desc"),
    "statType" -> Set("avg", "max", "accumulate", "statRound")
  )

  // Log only known names and canonical values; free-form input can contain credentials.
  def safeParameters(query: QueryParams): Seq[(String, String)] = {
    def single(name: String): Option[String] = {
      val values = query.getAll(name)
      Option.when(values.size == 1)(values.head)
    }

    val numbers = integers.flatMap(name => single(name).flatMap(_.toLongOption).map(value => name -> value.toString))
    val flags = booleans.flatMap(name => single(name).flatMap(_.toBooleanOption).map(value => name -> value.toString))
    val options = choices.flatMap { case (name, allowed) =>
      single(name).filter(allowed.contains).map(value => name -> value)
    }
    val accuracy = single("accuracy").flatMap(_.toDoubleOption).filter(_.isFinite)
      .map(value => "accuracy" -> value.toString)

    numbers ++ flags ++ options ++ accuracy
  }
}
