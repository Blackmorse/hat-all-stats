package com.blackmorse.hattid.web.service.cache

import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.databases.requests.matchdetails.StrengthRatingsRequest
import com.blackmorse.hattid.web.databases.requests.model.team.RoundStrengthRatings
import com.blackmorse.hattid.web.models.web.HattidError
import com.blackmorse.hattid.web.service.cache.DivisionStrengthCache.Key
import zio.cache.{Cache, Lookup}
import zio.{Duration, Exit, IO, Ref, UIO, ZIO, ZLayer}

final class DivisionStrengthCache private (
    cache: Cache[Key, HattidError, List[RoundStrengthRatings]],
    revisions: Ref[Map[Int, Long]]
) {
  def get(season: Int, leagueId: Int, divisionLevel: Int): IO[HattidError, List[RoundStrengthRatings]] =
    revisions.get.flatMap { current =>
      cache.get(Key(season, leagueId, divisionLevel, current.getOrElse(leagueId, 0L)))
    }

  def invalidateLeague(leagueId: Int): UIO[Unit] =
    // A query already running for this country can only populate the previous revision.
    revisions.update(current => current.updated(leagueId, current.getOrElse(leagueId, 0L) + 1))
}

object DivisionStrengthCache {
  private case class Key(season: Int, leagueId: Int, divisionLevel: Int, revision: Long)

  val layer: ZLayer[ClickhousePool, Nothing, DivisionStrengthCache] = ZLayer.fromZIO {
    make((season, leagueId, divisionLevel) => StrengthRatingsRequest.execute(season, leagueId, divisionLevel, None))
  }

  private[cache] def make[R](
      load: (Int, Int, Int) => ZIO[R, HattidError, List[RoundStrengthRatings]]
  ): ZIO[R, Nothing, DivisionStrengthCache] =
    for {
      revisions <- Ref.make(Map.empty[Int, Long])
      cache <- Cache.makeWith(
        capacity = 2048,
        lookup = Lookup((key: Key) => load(key.season, key.leagueId, key.divisionLevel))
      ) {
        case Exit.Success(_) => Duration.fromSeconds(1800)
        case Exit.Failure(_) => Duration.Zero
      }
    } yield new DivisionStrengthCache(cache, revisions)
}
