package com.blackmorse.hattid.web.zios

import com.blackmorse.hattid.web.donations.{BuyMeCoffeeConfig, DonationsService}
import com.blackmorse.hattid.web.models.web.HattidError
import com.blackmorse.hattid.web.oauth.{OauthCache, OauthService}
import com.blackmorse.hattid.web.openai.OpenAILive
import com.blackmorse.hattid.web.service.*
import com.blackmorse.hattid.web.service.cache.{DivisionStrengthCache, DreamTeamCache, OverviewCache}
import com.blackmorse.hattid.web.service.leagueinfo.LeagueInfoServiceZIO
import com.blackmorse.hattid.web.service.leagueunit.LeagueUnitCalculatorService
import com.blackmorse.hattid.web.webclients.{AccessConfig, ChppClient, CustomerConfig}
import zio.config.magnolia.deriveConfig
import zio.config.typesafe.TypesafeConfigProvider
import zio.http.*
import zio.{Config, Duration, Scope, ZEnvironment, ZIO, ZLayer, ZPool}

import java.sql.Connection
import java.util.Properties

case class DatabaseConfig(driver: String,
                          url: String,
                          logStatements: Boolean,
                          user: Option[String],
                          password: Option[String])

object DatabaseConfig {
  implicit val config: Config[DatabaseConfig] = deriveConfig[DatabaseConfig].nested("db", "default")
}

object HattidEnv {
  private val customerConfig = deriveConfig[CustomerConfig].nested("hattrick")
  private val accessConfig = deriveConfig[AccessConfig].nested("hattrick")
  private val buyMeCoffeeConfig = deriveConfig[BuyMeCoffeeConfig].nested("buymeacoffee").optional
  
  def env(configPath: String): ZIO[Scope, Throwable, ZEnvironment[HattidEnv]] = {
    val chppCustomerConfigLayer = ZLayer {
      TypesafeConfigProvider
        .fromHoconFilePath(configPath)
        .load(customerConfig)
    }
    
    val chppAccessConfigLayer = ZLayer {
      TypesafeConfigProvider
        .fromHoconFilePath(configPath)
        .load(accessConfig)
    }
    
    val databaseConfigLayer: ZLayer[Any, Config.Error, DatabaseConfig] = ZLayer {
      TypesafeConfigProvider
        .fromHoconFilePath(configPath)
        .load(DatabaseConfig.config)
    }

    val acquire: ZIO[DatabaseConfig, Nothing, Connection] = for {
      dbConfig <- ZIO.service[DatabaseConfig]
      url = s"${dbConfig.url}"
      properties = {
        val p = new Properties()
        p.setProperty("user", dbConfig.user.getOrElse("default"))
        p.setProperty("password", dbConfig.password.getOrElse(""))
        p
      }
    } yield {
//      Class.forName("")
//      com.clickhouse.jdbc.ClickHouseDriver.
      new ru.yandex.clickhouse.ClickHouseDriver().connect(url, properties)
//      DriverManager.getConnection(url, properties)
    }
    
    val oauthServiceLayer = chppCustomerConfigLayer >>> OauthService.make

    val acquireRelease = ZIO.acquireRelease(acquire)(conn => ZIO.succeed(conn.close()))

    val zPool = ZPool.make(
      get = acquireRelease,
      range = 10 to 20,
      timeToLive = Duration.fromMillis(30000L)
    )

    val leagueInfoLayer = LeagueInfoServiceZIO.layer
    val httpClientLayer: ZLayer[Any, Throwable, Client] = Client.default
    
    val chppClientLayer = (chppCustomerConfigLayer ++ chppAccessConfigLayer ++ httpClientLayer) >>> ChppClient.make
    val chppServiceLayer = chppClientLayer >>> ChppService.make

    val poolLayer: ZLayer[DatabaseConfig & Scope, Nothing, ZPool[Nothing, Connection]] = ZLayer.fromZIO(zPool)

    val oauthCacheLayer = (databaseConfigLayer ++ (databaseConfigLayer >>> poolLayer) ++ chppServiceLayer) >>> OauthCache.make
    
    val translationLayer = TranslationsService.layer.mapError(he => new Exception(he.toString))

    val donationsServiceLayer = ZLayer.fromZIO(
      TypesafeConfigProvider
        .fromHoconFilePath(configPath)
        .load(buyMeCoffeeConfig)
    ).flatMap(env => httpClientLayer >>> DonationsService.make(env.get))

    val res: ZIO[Scope, Throwable | HattidError, ZEnvironment[HattidEnv]] = for {
      chppClientEnv <- chppClientLayer.build
      chppServiceEnv <- chppServiceLayer.build
      chppAccessConfigEnv <- chppAccessConfigLayer.build
      chppCustomerConfigEnv <- chppCustomerConfigLayer.build
      databaseConfigEnv <- databaseConfigLayer.build
      serverEnv <- Server.defaultWithPort(9000).build
      httpClientEnv <- Client.default.build
      calculatorServiceEnv <- ZLayer.succeed(new LeagueUnitCalculatorService()).build
      teamServiceEnv <- ZLayer.succeed(new TeamsService()).build

      zPoolEnv <- (databaseConfigLayer >>> poolLayer).build
      httpClientEnv <- httpClientLayer.build
      leagueInfoEnv <- ((chppServiceLayer ++ chppCustomerConfigLayer ++ chppAccessConfigLayer ++ httpClientLayer ++ chppClientLayer ++ (databaseConfigLayer >>> poolLayer)) >>> leagueInfoLayer).build
      translationEnv <- ((chppCustomerConfigLayer ++ chppAccessConfigLayer ++ chppServiceLayer ++ httpClientLayer ++ chppClientLayer) >>> translationLayer).build
      similarMatchesServiceEnv <- ZLayer.succeed(new SimilarMatchesService()).build
      overviewCache <- (databaseConfigLayer >>> poolLayer >>> OverviewCache.layer).build
      divisionStrengthCache <- DivisionStrengthCache.layer.build.provideSomeEnvironment[Scope](_.union(zPoolEnv))
      dreamTeamCache <- (databaseConfigLayer >>> poolLayer >>> DreamTeamCache.make).build
      oauthServiceEnv <- oauthServiceLayer.build
      oauthCacheEnv <- oauthCacheLayer.build
      donationsEnv  <- donationsServiceLayer.build
      openAIEnv     <- OpenAILive.make.build
    } yield {
      serverEnv ++
        chppClientEnv ++
        chppServiceEnv ++
        chppAccessConfigEnv ++
        chppCustomerConfigEnv ++
        databaseConfigEnv ++
        httpClientEnv ++
        zPoolEnv ++
        leagueInfoEnv ++
        calculatorServiceEnv ++
        teamServiceEnv ++
        translationEnv ++
        similarMatchesServiceEnv ++
        overviewCache ++
        divisionStrengthCache ++
        dreamTeamCache ++
        oauthServiceEnv ++
        oauthCacheEnv ++
        donationsEnv ++
        openAIEnv
    }

    res
      .tapError(e => ZIO.logError(e.toString))
      .mapError{
        case e: HattidError => new Exception(e.toString)
        case e: Throwable => e
      }
  }
}
