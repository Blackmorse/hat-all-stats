package com.blackmorse.hattid.web.databases.dao

import anorm.{BatchSql, NamedParameter, SQL}
import com.blackmorse.hattid.web.models.clickhouse.OauthTokenCh
import io.github.gaelrenoux.tranzactio.DbException
import io.github.gaelrenoux.tranzactio.anorm.tzio
import zio.{ZIO, ZLayer, ZPool}
import zio.json.*

import java.sql.Connection

object InsertClickhouseDAO  {
  def insertOauthTokens(oauthTokenCh: OauthTokenCh): ZIO[ZPool[Nothing, Connection], DbException, Unit] = {
    ZIO.scoped {
      for {
        pool       <- ZIO.service[ZPool[Nothing, Connection]]
        connection <- pool.get
        _          <- tzio { implicit conn =>
          BatchSql("insert into hattrick.oauth_tokens values ({requestToken}, {accessToken}, {accessTokenSecret}, {time}, {userId})",
            Seq[NamedParameter](
              "requestToken" -> oauthTokenCh.requestToken,
              "accessToken" -> oauthTokenCh.accessToken,
              "accessTokenSecret" -> oauthTokenCh.accessTokenSecret,
              "time" -> oauthTokenCh.creationTime,
              "userId" -> oauthTokenCh.userId)
          ).execute()
        }.provide(ZLayer.succeed(connection))
      } yield ()
    }
  }

  def requestLogZio(routeTemplate: String, params: Seq[(String, String)]): ZIO[ZPool[Nothing, Connection], DbException, Unit] = {
    val (keys, values) = params.unzip
    ZIO.scoped {
      for {
        pool       <- ZIO.service[ZPool[Nothing, Connection]]
        connection <- pool.get
        _ <- tzio { implicit conn =>
          SQL("""INSERT INTO hattrick.request_log_buffer (event_time, url, keys, values)
                |SELECT now(), {url}, JSONExtract({keys}, 'Array(String)'), JSONExtract({values}, 'Array(String)')""".stripMargin)
            .on("url" -> routeTemplate, "keys" -> keys.toJson, "values" -> values.toJson)
            .execute()
        }.provide(ZLayer.succeed(connection))
      } yield ()
    }
  }
}
