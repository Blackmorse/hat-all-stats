package com.blackmorse.hattid.web.databases.requests.model.player

case class PlayerSnapshot(playerId: Long, firstName: String, lastName: String, age: Int,
                          teamId: Long, teamName: String, observedOn: String, nationality: Int,
                          leagueId: Int, divisionLevel: Int, leagueUnitId: Int, leagueUnitName: String,
                          season: Int, round: Int, salary: Long, tsi: Int, injuryLevel: Int)
