package com.blackmorse.hattid.web.databases.requests.openai

import anorm.RowParser
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.databases.requests.model.openai.{MatchPlayer, TeamRecentMatch}
import sqlbuilder.{Select, SqlBuilder}
import zio.ZIO

// The players of one team who played in the given matches (starters and substitutes that came on)
object MatchPlayersRequest extends ClickhouseRequest[MatchPlayer] {
  override val rowParser: RowParser[MatchPlayer] = MatchPlayer.mapper

  // Seasons, leagues and match ids are inlined: they come from TeamRecentMatchesRequest (the database), not from
  // the user. Seasons and leagues match the sorting key of player_stats, so only a few parts are read
  def builder(teamId: Long, matches: Seq[TeamRecentMatch]): SqlBuilder = {
    import sqlbuilder.SqlBuilder.implicits.*

    def in(values: Seq[Any]) = values.distinct.mkString("(", ", ", ")")

    Select("match_id", "player_id", "first_name", "last_name", "role_id", "played_minutes", "rating",
        "rating_end_of_match", "injury_level", "yellow_cards", "red_cards", "goals", "left_minute", "starting_lineup")
      .from("hattrick.player_stats")
      .where
        .and(s"season IN ${in(matches.map(_.season))}")
        .and(s"league_id IN ${in(matches.map(_.leagueId))}")
        .teamId(teamId)
        .and(s"match_id IN ${in(matches.map(_.matchId))}")
        .playedMinutes.greaterEqual(1)
      .orderBy("match_id".asc)
  }

  def execute(teamId: Long, matches: Seq[TeamRecentMatch]): DBIO[List[MatchPlayer]] =
    if (matches.isEmpty) ZIO.succeed(List())
    else wrapErrors {
      RestClickhouseDAO.executeZIO(builder(teamId, matches).sqlWithParameters().build, rowParser)
    }
}
