package com.blackmorse.hattid.web.databases.requests.oauthtokens

import anorm.RowParser
import com.blackmorse.hattid.web.databases.dao.RestClickhouseDAO
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest
import com.blackmorse.hattid.web.databases.requests.ClickhouseRequest.DBIO
import com.blackmorse.hattid.web.models.clickhouse.OauthTokenCh
import sqlbuilder.{Select, SqlBuilder}

object OauthTokensRequest extends ClickhouseRequest[OauthTokenCh] {
  override val rowParser: RowParser[OauthTokenCh] = OauthTokenCh.mapper

  def builder(requestToken: String): SqlBuilder = {
    import sqlbuilder.SqlBuilder.implicits._

    Select(
      "request_token",
      "accessToken",
      "accessTokenSecret",
      "creation_time",
      "user_id"
    ).from("hattrick.oauth_tokens")
      .where
      .requestToken(requestToken)
      .orderBy("creation_time".desc)
      .limit(1)
  }

  def execute(requestToken: String): DBIO[Option[OauthTokenCh]] = wrapErrorsOpt {
    RestClickhouseDAO.executeSingleOptZIO(builder(requestToken).sqlWithParameters().build, rowParser)
  }
}
