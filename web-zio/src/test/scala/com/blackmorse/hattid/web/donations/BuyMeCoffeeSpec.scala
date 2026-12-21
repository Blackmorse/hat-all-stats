package com.blackmorse.hattid.web.donations

import zio.json.*
import zio.test.*

import java.time.YearMonth

object BuyMeCoffeeSpec extends ZIOSpecDefault {
  private val may = YearMonth.of(2024, 5)

  private def supporter(coffees: Int, price: String, createdOn: String) =
    BmcSupporter(coffees, BigDecimal(price), createdOn)

  private val pageJson =
    """{
      |  "current_page": 1,
      |  "data": [
      |    {"support_id": 2, "support_coffees": 3, "support_coffee_price": "5.0000", "support_currency": "EUR",
      |     "support_created_on": "2024-05-14 10:23:11", "supporter_name": "Someone", "support_note": null},
      |    {"support_id": 1, "support_coffees": 1, "support_coffee_price": 4.5,
      |     "support_created_on": "2024-04-30T23:59:59.000000Z"}
      |  ],
      |  "next_page_url": "https://developers.buymeacoffee.com/api/v1/supporters?page=2",
      |  "total": 2
      |}""".stripMargin

  override def spec = suite("BuyMeCoffeeSpec")(
    test("decodes a supporters page with string and number prices") {
      val page = pageJson.fromJson[BmcSupportersPage]
      assertTrue(
        page == Right(BmcSupportersPage(
          data = List(
            supporter(3, "5", "2024-05-14 10:23:11"),
            supporter(1, "4.5", "2024-04-30T23:59:59.000000Z")
          ),
          next_page_url = Some("https://developers.buymeacoffee.com/api/v1/supporters?page=2")
        ))
      )
    },
    test("decodes the answer without supporters as an empty page") {
      assertTrue("""{"error": "No supporters"}""".fromJson[BmcSupportersPage] == Right(BmcSupportersPage()))
    },
    test("sums only the requested month") {
      val supporters = Seq(
        supporter(3, "5.0000", "2024-05-14 10:23:11"),
        supporter(1, "3.5", "2024-05-01 00:00:00"),
        supporter(2, "5", "2024-04-30 23:59:59"),
        supporter(1, "5", "2023-05-10 12:00:00"),
        supporter(1, "5", "garbage")
      )
      assertTrue(BuyMeCoffee.monthTotal(supporters, may) == BigDecimal("18.5"))
    },
    test("fetches the next page only while the page stays within the month") {
      val next = Some("https://developers.buymeacoffee.com/api/v1/supporters?page=2")
      val onlyMay = BmcSupportersPage(List(supporter(1, "5", "2024-05-02 10:00:00")), next)
      val reachesApril = BmcSupportersPage(List(supporter(1, "5", "2024-05-02 10:00:00"), supporter(1, "5", "2024-04-28 10:00:00")), next)
      val lastPage = onlyMay.copy(next_page_url = None)
      assertTrue(
        BuyMeCoffee.needsNextPage(onlyMay, may),
        !BuyMeCoffee.needsNextPage(reachesApril, may),
        !BuyMeCoffee.needsNextPage(lastPage, may),
        !BuyMeCoffee.needsNextPage(BmcSupportersPage(Nil, next), may)
      )
    },
    test("encodes the progress") {
      assertTrue(DonationsProgress(BigDecimal("12.50"), BigDecimal(30), "EUR").toJson == """{"collected":12.50,"goal":30,"currency":"EUR"}""")
    }
  )
}
