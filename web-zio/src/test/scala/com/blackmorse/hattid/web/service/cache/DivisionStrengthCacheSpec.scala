package com.blackmorse.hattid.web.service.cache

import com.blackmorse.hattid.web.databases.requests.model.team.StrengthRatingProfiles
import com.blackmorse.hattid.web.models.web.teams.StrengthProfile
import zio.{Promise, Ref, ZIO, durationInt}
import zio.test.*

object DivisionStrengthCacheSpec extends ZIOSpecDefault {
  def spec = suite("DivisionStrengthCache")(
    test("reuses division profiles by round and only refreshes the country that finished loading") {
      for {
        calls <- Ref.make(0)
        cache <- DivisionStrengthCache.make((_, _, _, _) => calls.updateAndGet(_ + 1).map(ratings))
        original <- cache.get(92, 1, 3, 6)
        reused <- cache.get(92, 1, 3, 6)
        otherRound <- cache.get(92, 1, 3, 7)
        otherCountry <- cache.get(92, 2, 3, 6)
        _ <- cache.invalidateLeague(1)
        refreshed <- cache.get(92, 1, 3, 6)
        stillCached <- cache.get(92, 2, 3, 6)
      } yield assertTrue(
        original == ratings(1),
        reused == original,
        otherRound == ratings(2),
        otherCountry == ratings(3),
        refreshed == ratings(4),
        stillCached == otherCountry
      )
    },
    test("a query started before invalidation cannot replace the refreshed profiles") {
      for {
        calls <- Ref.make(0)
        started <- Promise.make[Nothing, Unit]
        release <- Promise.make[Nothing, Unit]
        cache <- DivisionStrengthCache.make { (_, _, _, _) =>
          calls.updateAndGet(_ + 1).flatMap { count =>
            ZIO.when(count == 1)(started.succeed(()) *> release.await).as(ratings(count))
          }
        }
        pending <- cache.get(92, 1, 3, 7).fork
        _ <- started.await
        _ <- cache.invalidateLeague(1)
        refreshed <- cache.get(92, 1, 3, 7)
        _ <- release.succeed(())
        old <- pending.join
        cached <- cache.get(92, 1, 3, 7)
      } yield assertTrue(old == ratings(1), refreshed == ratings(2), cached == refreshed)
    },
    test("keeps profiles for a week when no round is loaded") {
      for {
        calls <- Ref.make(0)
        cache <- DivisionStrengthCache.make((_, _, _, _) => calls.updateAndGet(_ + 1).map(ratings))
        original <- cache.get(92, 1, 3, 7)
        _ <- TestClock.adjust(6.days)
        reused <- cache.get(92, 1, 3, 7)
        _ <- TestClock.adjust(25.hours)
        refreshed <- cache.get(92, 1, 3, 7)
      } yield assertTrue(original == ratings(1), reused == original, refreshed == ratings(2))
    }
  )

  private def ratings(attack: Int): StrengthRatingProfiles =
    StrengthRatingProfiles(Some(StrengthProfile(attack, 20, 30)), Some(StrengthProfile(attack + 1, 21, 31)))
}
