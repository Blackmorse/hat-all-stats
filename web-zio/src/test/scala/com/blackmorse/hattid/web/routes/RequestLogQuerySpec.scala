package com.blackmorse.hattid.web.routes

import zio.http.QueryParams
import zio.test.*

object RequestLogQuerySpec extends ZIOSpecDefault {
  def spec = suite("RequestLogQuery")(
    test("keeps known query parameters with validated values") {
      val query = QueryParams.decode("season=096&playedInLastMatch=true&sortBy=hatstats&statType=statRound")
      assertTrue(RequestLogQuery.safeParameters(query).toMap == Map(
        "season" -> "96",
        "playedInLastMatch" -> "true",
        "sortBy" -> "hatstats",
        "statType" -> "statRound"
      ))
    },
    test("omits credentials, free text, invalid values, and repeated parameters") {
      val query = QueryParams.decode(
        "oauth_token=fake&oauth_verifier=fake&openaiKey=fake&name=fake&sortBy=fake&season=fake&page=1&page=2"
      )
      assertTrue(RequestLogQuery.safeParameters(query).isEmpty)
    }
  )
}
