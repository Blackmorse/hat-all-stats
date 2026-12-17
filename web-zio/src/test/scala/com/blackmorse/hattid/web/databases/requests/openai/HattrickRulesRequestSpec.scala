package com.blackmorse.hattid.web.databases.requests.openai

import com.blackmorse.hattid.web.StringExt
import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import com.blackmorse.hattid.web.models.web.HattidInternalError
import zio.*
import zio.test.Assertion.{equalTo, fails, isSubtype}
import zio.test.{test, *}

object HattrickRulesRequestSpec extends ZIOSpecDefault:
  // Pool without connections: any attempt to query the database dies the test
  private val noDb: ZLayer[Any, Nothing, ClickhousePool] =
    ZLayer.scoped(ZPool.make(ZIO.dieMessage("DB must not be used"), 0 to 1, 1.minute))

  def spec = suite("HattrickRulesRequestSpec")(
    test("orders chunks by distance to the embedding") {
      val sql = HattrickRulesRequest.builder(Seq(0.5f, -1.25f, 2.0f)).sqlWithParameters().sql

      sql.normalizeEqualTo(
        """
          |select text
          | from hattrick.embeddings
          | order by L2Distance(vector, [0.5,-1.25,2.0]) asc
          | limit 10""".stripMargin)
    } +
      test("empty embedding fails without querying the database") {
        for {
          exit <- HattrickRulesRequest.execute(Seq()).provideLayer(noDb).exit
        } yield assert(exit)(fails(isSubtype[HattidInternalError](Assertion.anything)))
      } +
      test("NaN in embedding fails") {
        for {
          exit <- HattrickRulesRequest.execute(Seq(1.0f, Float.NaN)).provideLayer(noDb).exit
        } yield assert(exit)(fails(isSubtype[HattidInternalError](Assertion.anything)))
      }
  )
