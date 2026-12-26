package com.blackmorse.hattid.web.models.web.teams

import zio.json.{DeriveJsonEncoder, JsonEncoder}

case class StrengthProfile(attack: Double, defense: Double, midfield: Double)
object StrengthProfile {
  implicit val encoder: JsonEncoder[StrengthProfile] = DeriveJsonEncoder.gen[StrengthProfile]
}

case class StrengthComparison(club: Option[StrengthProfile], division: Option[StrengthProfile],
                              series: Option[StrengthProfile], leader: Option[StrengthProfile])
object StrengthComparison {
  implicit val encoder: JsonEncoder[StrengthComparison] = DeriveJsonEncoder.gen[StrengthComparison]
}

case class TeamStrengthRadar(season: Int, round: Option[Int], leaderName: Option[String],
                             seasonAverage: StrengthComparison, latestRound: StrengthComparison)
object TeamStrengthRadar {
  implicit val encoder: JsonEncoder[TeamStrengthRadar] = DeriveJsonEncoder.gen[TeamStrengthRadar]
}
