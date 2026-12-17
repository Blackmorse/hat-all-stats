package com.blackmorse.hattid.web.databases.requests.openai

import anorm.RowParser
import anorm.SqlParser.get
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.models.web.HattidInternalError
import sqlbuilder.{Select, SqlBuilder}
import zio.ZIO

object HattrickRulesRequest extends ClickhouseRequest[String] {
  val chunksLimit = 10

  override val rowParser: RowParser[String] = {
    get[String]("text")
  }

  // The vector is inlined as a literal: it consists of Floats produced by the embeddings API, not user input
  def builder(embedding: Seq[Float]): SqlBuilder = {
    import sqlbuilder.SqlBuilder.implicits.*

    Select("text")
      .from("hattrick.embeddings")
      .orderBy(s"L2Distance(vector, [${embedding.mkString(",")}])".asc)
      .limit(chunksLimit)
  }

  def execute(embedding: Seq[Float]): DBIO[List[String]] =
    if (embedding.isEmpty || embedding.exists(f => f.isNaN || f.isInfinite)) {
      ZIO.fail(HattidInternalError("Embedding vector is empty or invalid"))
    } else {
      wrapErrors {
        RestClickhouseDAO.executeZIO(builder(embedding).sqlWithParameters().build, rowParser)
      }
    }
}
