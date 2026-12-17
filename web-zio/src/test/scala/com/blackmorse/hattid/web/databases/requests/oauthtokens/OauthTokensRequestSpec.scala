package com.blackmorse.hattid.web.databases.requests.oauthtokens

import com.blackmorse.hattid.web.StringExt
import sqlbuilder.{StringParameter, ValueParameter}
import zio.*
import zio.test.Assertion.equalTo
import zio.test.{test, *}

object OauthTokensRequestSpec extends ZIOSpecDefault:
  def spec = suite("OauthTokensRequestSpec")(
    test("request token is passed as a parameter, not inlined") {
      val token = "abc' OR 1=1 --"
      val sqlParameters = OauthTokensRequest.builder(token).sqlWithParameters()
      val parameters = sqlParameters.parameters.collect { case p: ValueParameter[?] if p.value.isDefined => p }

      for {
        sqlCheck <- sqlParameters.sql.normalizeEqualTo(
          """
            |select request_token, accessToken, accessTokenSecret, creation_time, user_id
            | from hattrick.oauth_tokens
            | where ((request_token = {main_request_token_0}))
            | order by creation_time desc
            | limit 1""".stripMargin)
      } yield sqlCheck &&
        assert(sqlParameters.sql.contains(token))(equalTo(false)) &&
        assert(parameters.size)(equalTo(1)) &&
        assert(parameters.head.isInstanceOf[StringParameter])(equalTo(true)) &&
        assert(parameters.head.value)(equalTo(Some(token)))
    }
  )
