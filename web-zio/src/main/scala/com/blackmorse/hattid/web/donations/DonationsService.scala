package com.blackmorse.hattid.web.donations

import com.blackmorse.hattid.web.models.web.{BuyMeCoffeeError, HattidError}
import zio.*
import zio.cache.{Cache, Lookup}
import zio.http.{Client, Header, Request, Status}
import zio.json.*

import java.time.{YearMonth, ZoneOffset}

trait DonationsService {
  // None when Buy Me a Coffee isn't configured
  def currentMonthProgress: IO[HattidError, Option[DonationsProgress]]
}

object DonationsService {
  private val supportersUrl = "https://developers.buymeacoffee.com/api/v1/supporters"
  // Protects against an endless pagination loop; one page holds a few dozen supporters
  private val maxPages = 10
  private val requestTimeout = 20.seconds
  private val successTimeToLive = 1.hour
  // Short, so a BMC outage doesn't hide the progress for long, while not calling BMC on every page view
  private val failureTimeToLive = 5.minutes

  def timeToLive(exit: Exit[HattidError, BigDecimal]): Duration =
    if (exit.isSuccess) successTimeToLive else failureTimeToLive

  def make(config: Option[BuyMeCoffeeConfig]): ZLayer[Client, Nothing, DonationsService] = ZLayer.fromZIO {
    config match {
      case None => ZIO.succeed(NotConfiguredDonationsService)
      case Some(conf) =>
        for {
          client <- ZIO.service[Client]
          // Keyed by month, so a new month starts from zero without waiting for the old entry to expire
          cache  <- Cache.makeWith(
                      capacity = 2,
                      lookup = Lookup((month: YearMonth) => monthTotal(client, conf.token, month))
                    )(timeToLive)
        } yield new BuyMeCoffeeDonationsService(conf, cache)
    }
  }

  private def monthTotal(client: Client, token: String, month: YearMonth): IO[HattidError, BigDecimal] = {
    def loop(url: String, pagesLeft: Int, acc: List[BmcSupporter]): IO[HattidError, List[BmcSupporter]] =
      fetchPage(client, token, url).flatMap { page =>
        val all = acc ++ page.data
        page.next_page_url match {
          case Some(next) if pagesLeft > 1 && BuyMeCoffee.needsNextPage(page, month) => loop(next, pagesLeft - 1, all)
          case _ => ZIO.succeed(all)
        }
      }

    loop(supportersUrl, maxPages, Nil).map(BuyMeCoffee.monthTotal(_, month))
  }

  private def fetchPage(client: Client, token: String, url: String): IO[HattidError, BmcSupportersPage] =
    (for {
      response <- Client.batched(Request.get(url).addHeader(Header.Authorization.Bearer(token)))
                    .provideEnvironment(ZEnvironment(client))
                    .mapError(e => BuyMeCoffeeError(s"Request failed: ${e.getMessage}"))
      body     <- response.body.asString.mapError(e => BuyMeCoffeeError(s"Failed to read response: ${e.getMessage}"))
      page     <- response.status match {
                    // BMC answers 404 when there are no supporters at all
                    case Status.NotFound => ZIO.succeed(BmcSupportersPage())
                    case status if status.isSuccess =>
                      ZIO.fromEither(body.fromJson[BmcSupportersPage]).mapError(e => BuyMeCoffeeError(s"Failed to decode response: $e"))
                    case status => ZIO.fail(BuyMeCoffeeError(s"Buy Me a Coffee returned ${status.code}"))
                  }
    } yield page)
      .timeoutFail(BuyMeCoffeeError("Buy Me a Coffee did not respond in time"))(requestTimeout)
}

object NotConfiguredDonationsService extends DonationsService {
  override def currentMonthProgress: IO[HattidError, Option[DonationsProgress]] = ZIO.none
}

class BuyMeCoffeeDonationsService(config: BuyMeCoffeeConfig,
                                  cache: Cache[YearMonth, HattidError, BigDecimal]) extends DonationsService {
  override def currentMonthProgress: IO[HattidError, Option[DonationsProgress]] =
    for {
      // BMC dates are in UTC
      month     <- Clock.currentDateTime.map(dt => YearMonth.from(dt.withOffsetSameInstant(ZoneOffset.UTC)))
      collected <- cache.get(month)
    } yield Some(DonationsProgress(
      collected = collected.setScale(2, BigDecimal.RoundingMode.HALF_UP),
      goal = config.monthlyGoal,
      currency = config.currency
    ))
}
