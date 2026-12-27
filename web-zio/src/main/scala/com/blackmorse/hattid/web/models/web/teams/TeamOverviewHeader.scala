package com.blackmorse.hattid.web.models.web.teams

import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class TeamOverviewHeader(
  rankings: Option[TeamHeaderRankings],
  recentForm: Seq[TeamFormMatch],
  unbeatenStreak: Option[Int],
  fanclubSize: Option[Int]
)

object TeamOverviewHeader {
  implicit val jsonEncoder: JsonEncoder[TeamOverviewHeader] = DeriveJsonEncoder.gen[TeamOverviewHeader]
}

case class TeamHeaderRankings(
  season: Int,
  round: Int,
  countryHatstatsPosition: Int,
  countryHatstatsPercent: Option[Int],
  previousCountryHatstats: Option[RoundPosition],
  divisionHatstatsPosition: Option[Int],
  divisionHatstatsPercent: Option[Int],
  seriesHighlight: Option[SeriesRankingHighlight],
  founding: Option[FoundingHighlight],
  strengths: Seq[TeamStrengthRanking],
  ageHighlight: Option[FoundingHighlight]
)

object TeamHeaderRankings {
  implicit val jsonEncoder: JsonEncoder[TeamHeaderRankings] = DeriveJsonEncoder.gen[TeamHeaderRankings]
}

case class TeamStrengthRanking(metric: String, position: Int, percent: Int, divisionLevel: Option[Int])

object TeamStrengthRanking {
  implicit val jsonEncoder: JsonEncoder[TeamStrengthRanking] = DeriveJsonEncoder.gen[TeamStrengthRanking]
}

case class RoundPosition(season: Int, round: Int, position: Int)

object RoundPosition {
  implicit val jsonEncoder: JsonEncoder[RoundPosition] = DeriveJsonEncoder.gen[RoundPosition]
}

case class SeriesRankingHighlight(position: Int, metrics: Seq[String])

object SeriesRankingHighlight {
  implicit val jsonEncoder: JsonEncoder[SeriesRankingHighlight] = DeriveJsonEncoder.gen[SeriesRankingHighlight]
}

case class FoundingHighlight(olderThanPercent: Int, position: Int, divisionLevel: Option[Int])

object FoundingHighlight {
  implicit val jsonEncoder: JsonEncoder[FoundingHighlight] = DeriveJsonEncoder.gen[FoundingHighlight]
}

case class TeamFormMatch(
  matchId: Long,
  sourceSystem: String,
  opponent: String,
  goalsFor: Int,
  goalsAgainst: Int
)

object TeamFormMatch {
  implicit val jsonEncoder: JsonEncoder[TeamFormMatch] = DeriveJsonEncoder.gen[TeamFormMatch]
}
