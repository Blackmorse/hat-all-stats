package com.blackmorse.hattid.web.donations

import zio.json.*

import java.time.YearMonth
import scala.util.Try

// `buymeacoffee` section of the config. The whole section is optional: without it the donation progress isn't shown
case class BuyMeCoffeeConfig(token: String, monthlyGoal: BigDecimal, currency: String)

// One-time supporter, as returned by GET https://developers.buymeacoffee.com/api/v1/supporters
case class BmcSupporter(support_coffees: Int,
                        support_coffee_price: BigDecimal,
                        support_created_on: String)

object BmcSupporter {
  // BMC sends the price as a string ("5.0000"); accept a plain number too
  private given priceDecoder: JsonDecoder[BigDecimal] =
    JsonDecoder[String].mapOrFail(s => Try(BigDecimal(s)).toEither.left.map(_ => s"Not a number: $s"))
      .orElse(JsonDecoder.scalaBigDecimal)

  given decoder: JsonDecoder[BmcSupporter] = DeriveJsonDecoder.gen[BmcSupporter]
}

// Laravel-style paginated page. Without any supporters BMC answers {"error": "No supporters"}, hence the default
case class BmcSupportersPage(data: List[BmcSupporter] = Nil, next_page_url: Option[String] = None)

object BmcSupportersPage {
  given decoder: JsonDecoder[BmcSupportersPage] = DeriveJsonDecoder.gen[BmcSupportersPage]
}

case class DonationsProgress(collected: BigDecimal, goal: BigDecimal, currency: String)

object DonationsProgress {
  given encoder: JsonEncoder[DonationsProgress] = DeriveJsonEncoder.gen[DonationsProgress]
}

object BuyMeCoffee {
  // Dates look like "2024-05-14 10:23:11" (or ISO 8601); the first 7 characters are the year and month
  def month(supporter: BmcSupporter): Option[YearMonth] =
    Try(YearMonth.parse(supporter.support_created_on.take(7))).toOption

  def amount(supporter: BmcSupporter): BigDecimal =
    supporter.support_coffee_price * supporter.support_coffees

  def monthTotal(supporters: Seq[BmcSupporter], yearMonth: YearMonth): BigDecimal =
    supporters.filter(s => month(s).contains(yearMonth)).map(amount).sum

  // Supporters come newest first, so a page that reaches into earlier months is the last one needed
  def needsNextPage(page: BmcSupportersPage, yearMonth: YearMonth): Boolean =
    page.next_page_url.isDefined && page.data.nonEmpty &&
      !page.data.exists(s => month(s).exists(_.isBefore(yearMonth)))
}
