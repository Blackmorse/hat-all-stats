package com.blackmorse.hattid.web.routes

import com.blackmorse.hattid.web.donations.DonationsService
import com.blackmorse.hattid.web.models.web.HattidError
import zio.ZIO
import zio.http.*
import zio.json.*

object DonationsRoutes {
  val routes: Seq[Route[DonationsService, HattidError]] = Seq(
    // This month's donations and the goal. 204 when Buy Me a Coffee isn't configured
    Method.GET / "api" / "donations" / "month" -> handler {
      ZIO.serviceWithZIO[DonationsService](_.currentMonthProgress).map {
        case Some(progress) => Response.json(progress.toJson)
        case None => Response(Status.NoContent)
      }
    }
  )
}
