package com.blackmorse.hattid.web.oauth

import com.blackmorse.hattid.web.models.web.{HattidError, OauthError, UserContext}
import zio.*
import zio.cache.{Cache, Lookup}
import zio.test.Assertion.*
import zio.test.{test, *}

object OauthCacheSpec extends ZIOSpecDefault:
  private val user = UserContext(1L, "manager", Seq(UserContext.Team(10L, "Team")))

  // A cache with the production time-to-live policy, whose lookup fails `failures` times before succeeding
  private def cache(failures: Int) =
    for {
      calls <- Ref.make(0)
      cache <- Cache.makeWith(
        capacity = 10,
        lookup = Lookup((_: String) =>
          calls.updateAndGet(_ + 1).flatMap { n =>
            if (n <= failures) ZIO.fail[HattidError](OauthError(new RuntimeException("CHPP is down")))
            else ZIO.succeed(user)
          })
      )(OauthCache.timeToLive)
    } yield (cache, calls)

  def spec = suite("OauthCacheSpec")(
    test("a failed lookup is retried on the next request") {
      for {
        (cache, calls) <- cache(failures = 1)
        first  <- cache.get("token").exit
        _      <- TestClock.adjust(1.milli)
        second <- cache.get("token").exit
        count  <- calls.get
      } yield assert(first)(fails(isSubtype[OauthError](anything))) &&
        assert(second)(succeeds(equalTo(user))) &&
        assert(count)(equalTo(2))
    } +
      test("a successful lookup is kept for an hour") {
        for {
          (cache, calls) <- cache(failures = 0)
          _          <- cache.get("token")
          _          <- TestClock.adjust(59.minutes)
          _          <- cache.get("token")
          cached     <- calls.get
          _          <- TestClock.adjust(2.minutes)
          _          <- cache.get("token")
          afterHour  <- calls.get
        } yield assert(cached)(equalTo(1)) && assert(afterHour)(equalTo(2))
      }
  )
