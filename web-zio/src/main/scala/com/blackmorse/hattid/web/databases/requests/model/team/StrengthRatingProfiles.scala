package com.blackmorse.hattid.web.databases.requests.model.team

import anorm.{RowParser, ~}
import anorm.SqlParser.get
import com.blackmorse.hattid.web.models.web.teams.StrengthProfile

case class StrengthRatingProfiles(seasonAverage: Option[StrengthProfile], latestRound: Option[StrengthProfile])

object StrengthRatingProfiles {
  val empty: StrengthRatingProfiles = StrengthRatingProfiles(None, None)

  private def profile(prefix: String): RowParser[Option[StrengthProfile]] =
    (get[Option[Double]](s"${prefix}_attack") ~ get[Option[Double]](s"${prefix}_defense") ~
      get[Option[Double]](s"${prefix}_midfield")).map { case attack ~ defense ~ midfield =>
        for {
          attackRating <- attack
          defenseRating <- defense
          midfieldRating <- midfield
        } yield StrengthProfile(attackRating, defenseRating, midfieldRating)
      }

  val mapper: RowParser[StrengthRatingProfiles] =
    (profile("season") ~ profile("latest")).map { case season ~ latest =>
      StrengthRatingProfiles(season, latest)
    }
}
