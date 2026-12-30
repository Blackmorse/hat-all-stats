package com.blackmorse.hattid.web.service.cache

import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.matchdetails.DivisionStrengthRatingsRequest
import com.blackmorse.hattid.web.databases.requests.model.team.StrengthRatingProfiles
import com.blackmorse.hattid.web.models.web.HattidError
import com.blackmorse.hattid.web.service.cache.DivisionStrengthCache.Key
import zio.cache.{Cache, Lookup}
import zio.{Duration, Exit, IO, Ref, UIO, ZIO, ZLayer}

final class DivisionStrengthCache private (
    cache: Cache[Key, HattidError, StrengthRatingProfiles],
    revisions: Ref[Map[Int, Long]]
) {
  def get(season: Int, leagueId: Int, divisionLevel: Int, round: Int): IO[HattidError, StrengthRatingProfiles] =
    revisions.get.flatMap { current =>
      cache.get(Key(season, leagueId, divisionLevel, round, current.getOrElse(leagueId, 0L)))
    }

  def invalidateLeague(leagueId: Int): UIO[Unit] =
    // A query already running for this country can only populate the previous revision.
    revisions.update(current => current.updated(leagueId, current.getOrElse(leagueId, 0L) + 1))
}

object DivisionStrengthCache {
  private case class Key(season: Int, leagueId: Int, divisionLevel: Int, round: Int, revision: Long)

  val layer: ZLayer[ClickhousePool, Nothing, DivisionStrengthCache] = ZLayer.fromZIO {
    make(DivisionStrengthRatingsRequest.execute)
  }

  private[cache] def make[R](
      load: (Int, Int, Int, Int) => ZIO[R, HattidError, StrengthRatingProfiles]
  ): ZIO[R, Nothing, DivisionStrengthCache] =
    for {
      revisions <- Ref.make(Map.empty[Int, Long])
      cache <- Cache.makeWith(
        capacity = 2048,
        lookup = Lookup((key: Key) => load(key.season, key.leagueId, key.divisionLevel, key.round))
      ) {
        case Exit.Success(_) => Duration.fromSeconds(7 * 24 * 60 * 60)
        case Exit.Failure(_) => Duration.Zero
      }
    } yield new DivisionStrengthCache(cache, revisions)
}
