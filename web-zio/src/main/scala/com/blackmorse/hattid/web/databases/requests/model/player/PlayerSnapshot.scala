package com.blackmorse.hattid.web.databases.requests.model.player

case class PlayerSnapshot(playerId: Long, firstName: String, lastName: String, age: Int,
                          teamId: Long, teamName: String, observedOn: String, nationality: Int)
