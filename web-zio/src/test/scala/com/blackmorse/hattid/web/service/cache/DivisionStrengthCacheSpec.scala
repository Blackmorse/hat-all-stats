package com.blackmorse.hattid.web.service.cache

import com.blackmorse.hattid.web.databases.requests.model.team.RoundStrengthRatings
import zio.{Promise, Ref, ZIO}
import zio.test.*

object DivisionStrengthCacheSpec extends ZIOSpecDefault {
  def spec = suite("DivisionStrengthCache")(
    test("reuses division totals and only refreshes the country that finished loading") {
      for {
        calls <- Ref.make(0)
        cache <- DivisionStrengthCache.make((_, _, _) =>
          calls.updateAndGet(_ + 1).map(count => List(ratings(count))))
        original <- cache.get(92, 1, 3)
        reused <- cache.get(92, 1, 3)
        otherCountry <- cache.get(92, 2, 3)
        _ <- cache.invalidateLeague(1)
        refreshed <- cache.get(92, 1, 3)
        stillCached <- cache.get(92, 2, 3)
      } yield assertTrue(
        original == List(ratings(1)),
        reused == original,
        otherCountry == List(ratings(2)),
        refreshed == List(ratings(3)),
        stillCached == otherCountry
      )
    },
    test("a query started before invalidation cannot replace the refreshed totals") {
      for {
        calls <- Ref.make(0)
        started <- Promise.make[Nothing, Unit]
        release <- Promise.make[Nothing, Unit]
        cache <- DivisionStrengthCache.make { (_, _, _) =>
          calls.updateAndGet(_ + 1).flatMap { count =>
            ZIO.when(count == 1)(started.succeed(()) *> release.await).as(List(ratings(count)))
          }
        }
        pending <- cache.get(92, 1, 3).fork
        _ <- started.await
        _ <- cache.invalidateLeague(1)
        refreshed <- cache.get(92, 1, 3)
        _ <- release.succeed(())
        old <- pending.join
        cached <- cache.get(92, 1, 3)
      } yield assertTrue(old == List(ratings(1)), refreshed == List(ratings(2)), cached == refreshed)
    }
  )

  private def ratings(round: Int): RoundStrengthRatings =
    RoundStrengthRatings(round, 0L, 1L, 10, 20, 30)
}
