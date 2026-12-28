package com.blackmorse.hattid.web.routes

import com.blackmorse.hattid.web.models.web.HattidError
import com.blackmorse.hattid.web.service.PlayerService
import com.blackmorse.hattid.web.zios.HattidEnv
import zio.http.*
import zio.json.*

object PlayerRoutes {
  private val GetPlayer = Method.GET / "api" / "player" / long("playerId")

  val routes: Seq[Route[HattidEnv, HattidError]] = Seq(
    GetPlayer -> handler { (playerId: Long, _: Request) =>
      PlayerService.levelData(playerId).map(data => Response.json(data.toJson))
    },
    GetPlayer / "playerDetails" -> handler { (playerId: Long, _: Request) =>
      PlayerService.details(playerId).map(details => Response.json(details.toJson))
    }
  )
}
