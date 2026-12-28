package com.blackmorse.hattid.web.service

import chpp.commonmodels.MatchType
import chpp.teamdetails.models.{Team, TeamDetails}
import com.blackmorse.hattid.web.databases.requests.matchdetails.{ClubBestMatchesRequest, SeriesTeamRatingsRequest, StrengthRatingsRequest}
import com.blackmorse.hattid.web.databases.requests.model.team.{CreatedSameTimeTeam, RoundStrengthRatings, SeriesTeamRatings}
import com.blackmorse.hattid.web.databases.requests.playerstats.player.LatestPlayerSnapshotsRequest
import com.blackmorse.hattid.web.databases.requests.playerstats.team.{ClubDreamTeamRequest, HallOfFameRecordsRequest}
import com.blackmorse.hattid.web.models.web.teams.{ClubBestMatch, ClubDreamTeamCandidate, ClubDreamTeamType}
import com.blackmorse.hattid.web.databases.requests.teamdetails.{FoundingCountsRequest, TeamsCreatedSameTimeRequest}
import com.blackmorse.hattid.web.databases.requests.teamrankings.{CompareTeamRankingsRequest, TeamRankingsRequest, TeamStrengthCounts, TeamStrengthCountsRequest}
import com.blackmorse.hattid.web.models.clickhouse.TeamRankings
import com.blackmorse.hattid.web.models.web.{HattidError, NotFoundError, TeamComparison}
import com.blackmorse.hattid.web.models.web.matches.MatchLogos
import com.blackmorse.hattid.web.models.web.player.AvatarPart
import com.blackmorse.hattid.web.models.web.teams.{HallOfFameEntry, HallOfFamePlayer, HallOfFamePlayerStatus}
import com.blackmorse.hattid.web.models.web.teams.{FoundingHighlight, RoundPosition, SeriesRankingHighlight, StrengthComparison, StrengthProfile, TeamFormMatch, TeamHeaderRankings, TeamOverviewHeader, TeamStrengthRadar, TeamStrengthRanking}
import com.blackmorse.hattid.web.service.cache.DivisionStrengthCache
import com.blackmorse.hattid.web.service.leagueinfo.LeagueInfoServiceZIO
import com.blackmorse.hattid.web.zios.CHPPServices
import com.blackmorse.hattid.web.databases.ClickhousePool.ClickhousePool
import zio.ZIO
import zio.http.Client
import zio.json.{DeriveJsonEncoder, JsonEncoder}

import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Date

case class CreatedSameTimeTeamExtended(season: Int,
                                       round: Int,
                                       createdSameTimeTeam: CreatedSameTimeTeam)

object CreatedSameTimeTeamExtended {
  implicit val jsonEncoder: JsonEncoder[CreatedSameTimeTeamExtended] = DeriveJsonEncoder.gen[CreatedSameTimeTeamExtended]
}

trait HattrickPeriod

case object Round extends HattrickPeriod
case object Season extends HattrickPeriod
case class Weeks(weeksNumber: Int) extends HattrickPeriod

class TeamsService{

  private val firstSeasonFirstDate = new SimpleDateFormat("yyyy-MM-dd").parse("1997-09-28") //1 season 1 day!

  private val weekMs: Long = 1000L * 3600 * 24 * 7
  private val seasonMs = weekMs * 16

  def foundedSeason(team: Team): Int = getSeasonAndRoundFromDate(team.foundedDate)._1

  def clubBestMatches(teamId: Long): ZIO[ChppService & ClickhousePool, HattidError, List[ClubBestMatch]] =
    for {
      records <- ClubBestMatchesRequest.execute(teamId)
      chpp <- ZIO.service[ChppService]
      teamIds = records.flatMap(record => List(record.teamMatch.homeTeam.teamId, record.teamMatch.awayTeam.teamId)).distinct
      withStars = ZIO.foreachPar(records) { record =>
        val matc = record.teamMatch
        chpp.matchStars(matc.matchId, matc.homeTeam.teamId, matc.awayTeam.teamId)
          .map(stars => record.copy(homeStars = stars.home, awayStars = stars.away))
      }
      logosByTeam = ZIO.foreachPar(teamIds)(id => chpp.optionalTeamLogo(id).map(id -> _)).map(_.toMap)
      (matches, logos) <- withStars.zipPar(logosByTeam)
    } yield matches.map { record =>
      val matc = record.teamMatch
      record.copy(logos = Some(MatchLogos(logos(matc.homeTeam.teamId), logos(matc.awayTeam.teamId))))
    }

  def clubDreamTeam(teamId: Long, dreamTeamType: ClubDreamTeamType): ZIO[ChppService & ClickhousePool, HattidError, List[ClubDreamTeamCandidate]] =
    for {
      candidates <- ClubDreamTeamRequest.execute(teamId, dreamTeamType)
      chppService <- ZIO.service[ChppService]
      avatars <- if candidates.isEmpty || !teamId.isValidInt then ZIO.succeed(Map.empty[Long, Seq[AvatarPart]])
                 else chppService.getTeamAvatars(teamId.toInt).orElseSucceed(Map.empty)
    } yield candidates.map(candidate =>
      candidate.copy(avatar = avatars.getOrElse(candidate.player.playerSortingKey.playerId, Seq.empty))
    )

  def hallOfFame(teamId: Long): ZIO[ChppService & ClickhousePool, HattidError, List[HallOfFameEntry]] =
    for {
      chppService <- ZIO.service[ChppService]
      records <- HallOfFameRecordsRequest.execute(teamId)
      players <- ZIO.foreachPar(records.map(_.playerId).distinct) { playerId =>
        hallOfFamePlayer(chppService, playerId).map(playerId -> _)
      }
      archivedIds = players.collect { case (playerId, Left(_)) => playerId }
      snapshots <- LatestPlayerSnapshotsRequest.execute(archivedIds)
      livePlayers = players.collect { case (playerId, Right(player)) => playerId -> player }
      statuses = players.collect { case (playerId, Left(status)) => playerId -> status }.toMap
      archivedPlayers = snapshots.map { snapshot =>
        snapshot.playerId -> HallOfFamePlayer(
          snapshot.playerId, snapshot.firstName, snapshot.lastName, snapshot.age,
          snapshot.teamId, snapshot.teamName, snapshot.nationality, Seq.empty,
          statuses(snapshot.playerId), Some(snapshot.observedOn)
        )
      }
      byId = (livePlayers ++ archivedPlayers).toMap
    } yield records.flatMap(record => byId.get(record.playerId).map { player =>
      HallOfFameEntry(record.category, record.value, record.matchId, record.matchDate, record.position, player)
    })

  private def hallOfFamePlayer(chppService: ChppService, playerId: Long)
      : ZIO[Any, Nothing, Either[HallOfFamePlayerStatus, HallOfFamePlayer]] =
    import HallOfFamePlayerStatus.*

    chppService.fetchPlayerDetails(playerId).foldZIO(
      {
        case _: NotFoundError => ZIO.succeed(Left(Inactive))
        case _ => ZIO.succeed(Left(Unavailable))
      },
      details => {
        val player = details.player
        val club = player.owningTeam
        if (club.teamId <= 0) ZIO.succeed(Left(Inactive))
        else chppService.getPlayerAvatar(club.teamId.toInt, playerId).orElseSucceed(Seq.empty).map { avatar =>
          Right(HallOfFamePlayer(
            playerId, player.firstName, player.lastName, player.age * 112 + player.ageDays,
            club.teamId, club.teamName, player.nativeLeagueId, avatar, Active, None
          ))
        }
      }
    )

  def strengthRadar(teamId: Long): ZIO[ChppService & LeagueInfoServiceZIO & ClickhousePool & DivisionStrengthCache, HattidError, TeamStrengthRadar] =
    for {
      chppService <- ZIO.service[ChppService]
      (team, _) <- chppService.getTeamById(teamId)
      leagueId = team.league.leagueId
      series = team.leagueLevelUnit
      leagueInfo <- ZIO.service[LeagueInfoServiceZIO]
      (season, standings) <- leagueInfo.currentSeason(leagueId).zipPar(chppService.leagueDetails(series.leagueLevelUnitId))
      divisionCache <- ZIO.service[DivisionStrengthCache]
      (divisionRatings, seriesRatings) <- divisionCache.get(season, leagueId, series.leagueLevel)
        .zipPar(StrengthRatingsRequest.execute(season, leagueId, series.leagueLevel, Some(series.leagueLevelUnitId)))
      round = seriesRatings.map(_.round).maxOption
      leader = standings.teams.find(_.position == 1)
      clubRatings = seriesRatings.filter(_.teamId == teamId)
      leaderRatings = seriesRatings.filter(row => leader.exists(_.teamId == row.teamId))
    } yield {
      def compare(inWindow: RoundStrengthRatings => Boolean): StrengthComparison =
        StrengthComparison(
          averageStrength(clubRatings.filter(inWindow)),
          averageStrength(divisionRatings.filter(inWindow)),
          averageStrength(seriesRatings.filter(inWindow)),
          averageStrength(leaderRatings.filter(inWindow))
        )

      TeamStrengthRadar(season, round, leader.map(_.teamName),
        seasonAverage = compare(row => round.exists(row.round <= _)),
        latestRound = compare(row => round.contains(row.round)))
    }

  private def averageStrength(rows: List[RoundStrengthRatings]): Option[StrengthProfile] = {
    val count = rows.map(_.matchCount).sum
    Option.when(count > 0) {
      StrengthProfile(
        rows.map(_.attackTotal).sum / count,
        rows.map(_.defenseTotal).sum / count,
        rows.map(_.midfieldTotal).sum / count
      )
    }
  }

  def overviewHeader(teamId: Long): ZIO[ChppService & LeagueInfoServiceZIO & ClickhousePool, HattidError, TeamOverviewHeader] =
    for {
      chppService <- ZIO.service[ChppService]
      (team, _)   <- chppService.getTeamById(teamId)
      (rankings, recentForm) <- headerRankings(team).zipPar(recentLeagueForm(chppService, teamId))
    } yield TeamOverviewHeader(
      rankings,
      recentForm,
      team.numberOfUndefeated,
      Some(team.fanclub.fanclubSize).filter(_ > 0)
    )

  private def recentLeagueForm(chppService: ChppService, teamId: Long): ZIO[Any, HattidError, Seq[TeamFormMatch]] = {
    val formSize = 5

    for {
      matches <- chppService.matches(teamId)
      recent = matches.team.matchList
        .filter(m => m.matchType == MatchType.LEAGUE_MATCH && m.status == "FINISHED")
        .flatMap { m =>
          for {
            homeGoals <- m.homeGoals
            awayGoals <- m.awayGoals
          } yield m.matchDate.getTime -> formMatch(m.matchId, m.sourceSystem, m.homeTeam.homeTeamId == teamId,
            (m.homeTeam.homeTeamName, homeGoals), (m.awayTeam.awayTeamName, awayGoals))
        }
        .distinctBy(_._2.matchId)
      // The recent CHPP feed can contain fewer than five finished league matches.
      archive <- ZIO.when(recent.size < formSize) {
        chppService.matchesArchive(teamId)
          .tapError(error => ZIO.logWarning(s"Could not load archived league results for team $teamId: $error"))
          .option
      }
      archived = archive.flatten.toSeq.flatMap(_.team.matchList)
        .filter(_.matchType == MatchType.LEAGUE_MATCH)
        .map { m =>
          m.matchDate.getTime -> formMatch(m.matchId, "Hattrick", m.homeTeam.homeTeamId == teamId,
            (m.homeTeam.homeTeamName, m.homeGoals), (m.awayTeam.awayTeamName, m.awayGoals))
        }
    } yield (recent ++ archived)
      .distinctBy(_._2.matchId)
      .sortBy { case (date, result) => (date, result.matchId) }
      .takeRight(formSize)
      .reverse
      .map(_._2)
  }

  private def formMatch(matchId: Long, sourceSystem: String, isHome: Boolean,
                        home: (String, Int), away: (String, Int)): TeamFormMatch = {
    val ((_, goalsFor), (opponent, goalsAgainst)) = if (isHome) (home, away) else (away, home)
    TeamFormMatch(matchId, sourceSystem, opponent, goalsFor, goalsAgainst)
  }

  private def headerRankings(team: Team): ZIO[LeagueInfoServiceZIO & ClickhousePool, HattidError, Option[TeamHeaderRankings]] = {
    val leagueId = team.league.leagueId
    val division = team.leagueLevelUnit.leagueLevel

    for {
      snapshots <- TeamRankingsRequest.execute(None, None, leagueId, team.teamId)
      countryRankings = snapshots.filter(_.rankType == "league_id").sortBy(r => (r.season, r.round)).reverse
      result <- ZIO.foreach(countryRankings.headOption) { current =>
        val previous = countryRankings.find(r => r.season != current.season || r.round != current.round)
        val snapshotDivision = snapshots.find(r =>
          r.rankType == "division_level" && r.season == current.season && r.round == current.round && r.divisionLevel == current.divisionLevel)
        val divisionRanking = snapshotDivision.filter(_.divisionLevel == division)
        val countryPosition = current.hatstatsPosition + 1
        val divisionPosition = divisionRanking.map(_.hatstatsPosition + 1)

        for {
          leagueInfo <- ZIO.service[LeagueInfoServiceZIO]
          percentFor = (position: Int, divisionLevel: Option[Int]) =>
            leagueInfo.numberOfTeamsForLeaguePerRound(leagueId, divisionLevel, current.season).option.map { counts =>
              counts.flatMap(_.find(_._1 == current.round)).map(_._2)
                .filter(_ >= position).map(total => math.ceil(100.0 * position / total).toInt)
            }
          (countryPercent, divisionPercent) <- percentFor(countryPosition, None).zipPar(
            ZIO.foreach(divisionPosition)(position => percentFor(position, Some(division))).map(_.flatten)
          )
          seriesHighlight <- SeriesTeamRatingsRequest
            .execute(current.season, leagueId, division, team.leagueLevelUnit.leagueLevelUnitId, current.round)
            .map(ratings => bestSeriesRanking(team.teamId, ratings))
          (countryAge, divisionAge, counts) <- foundingHighlight(team, current, None)
            .zipPar(ZIO.foreach(snapshotDivision)(row => foundingHighlight(team, row, Some(row.divisionLevel))).map(_.flatten))
            .zipPar(TeamStrengthCountsRequest.execute(leagueId, current.season, current.round))
        } yield TeamHeaderRankings(
          season = current.season,
          round = current.round,
          countryHatstatsPosition = countryPosition,
          countryHatstatsPercent = countryPercent,
          previousCountryHatstats = previous.map(r => RoundPosition(r.season, r.round, r.hatstatsPosition + 1)),
          divisionHatstatsPosition = divisionPosition,
          divisionHatstatsPercent = divisionPercent,
          seriesHighlight = seriesHighlight,
          founding = countryAge.map(_._2),
          strengths = bestStrengthRankings(current, snapshotDivision, counts),
          ageHighlight = (countryAge.toList ++ divisionAge)
            .filter(_._1 > 65)
            .maxByOption(_._1)
            .map(_._2)
        )
      }
    } yield result
  }

  private def bestStrengthRankings(country: TeamRankings, division: Option[TeamRankings],
                                   counts: List[TeamStrengthCounts]): Seq[TeamStrengthRanking] = {
    val countsByDivision = counts.map(count => count.divisionLevel -> count).toMap
    val scopes = Seq(None -> country) ++ division.map(row => Some(row.divisionLevel) -> row)

    val candidates = scopes.flatMap { case (divisionLevel, row) =>
      countsByDivision.get(divisionLevel.getOrElse(0)).toSeq.flatMap { count =>
        // Unmatched joins leave both the value and position at zero. Zero positions with a value are valid leaders.
        val metrics = Seq(
          ("hatstats", row.hatstatsPosition, count.matchRatings, row.hatstats > 0),
          ("attack", row.attackPosition, count.matchRatings, row.hatstats > 0),
          ("defense", row.defensePosition, count.matchRatings, row.hatstats > 0),
          ("midfield", row.midfieldPosition, count.matchRatings, row.hatstats > 0),
          ("loddar_stats", row.loddarStatsPosition, count.matchRatings, row.hatstats > 0),
          ("rating", row.ratingPosition, count.rating, row.rating > 0),
          ("tsi", row.tsiPosition, count.tsi, row.tsi > 0),
          ("power_rating", row.powerRatingPosition, count.powerRating, row.powerRating > 0)
        )
        metrics.collect {
          case (metric, index, total, true) if total > 1 && index >= 0 && index < total =>
            val percent = 100.0 * (index + 1) / total
            percent -> TeamStrengthRanking(metric, index + 1, math.ceil(percent).toInt, divisionLevel)
        }
      }
    }

    candidates
      .sortBy { case (percent, ranking) => (percent, ranking.divisionLevel.isDefined) }
      .distinctBy(_._2.metric)
      .take(5)
      .map(_._2)
  }

  private def bestSeriesRanking(teamId: Long, ratings: List[SeriesTeamRatings]): Option[SeriesRankingHighlight] =
    ratings.find(_.teamId == teamId).map { team =>
      val metrics: Seq[(String, SeriesTeamRatings => Int)] = Seq(
        "hatstats" -> (_.hatstats),
        "midfield" -> (_.midfield),
        "defense" -> (_.defense),
        "attack" -> (_.attack)
      )
      val positions = metrics.map { case (name, value) =>
        val teamValue = value(team)
        val ahead = ratings.count { other =>
          val otherValue = value(other)
          otherValue > teamValue || (otherValue == teamValue && other.teamId < teamId)
        }
        name -> (ahead + 1)
      }
      val best = positions.map(_._2).min
      SeriesRankingHighlight(best, positions.collect { case (name, position) if position == best => name })
    }

  private def foundingHighlight(team: Team, ranking: TeamRankings,
                                divisionLevel: Option[Int]): ZIO[ClickhousePool, HattidError, Option[(Double, FoundingHighlight)]] = {
    val founded = new java.sql.Date(ranking.founded.getTime).toLocalDate
    val currentFounded = team.foundedDate.toInstant.atZone(ZoneId.of("CET")).toLocalDate
    if (founded != currentFounded || founded.toEpochDay <= 0) ZIO.none
    else FoundingCountsRequest
      .execute(team.league.leagueId, ranking.season, ranking.round, founded.toEpochDay, divisionLevel)
      .map(_.collect {
        // The stored rank breaks same-day ties by team ID. Only count strictly younger clubs.
        case (total, younger) if total > 1 && ranking.foundedPosition < total - younger =>
          val percent = 100.0 * younger / (total - 1)
          percent -> FoundingHighlight(percent.toInt, ranking.foundedPosition + 1, divisionLevel)
      })
  }

  def teamsCreatedSamePeriod(period: HattrickPeriod, 
                             foundedDate: Date,
                             leagueId: Int): ZIO[LeagueInfoServiceZIO & ClickhousePool, HattidError, List[CreatedSameTimeTeamExtended]] = {
    val ranges = getSeasonAndRoundRanges(foundedDate)

    val range = period match {
      case Round => ranges.roundRange
      case Season => ranges.seasonRange
      case Weeks(weeksNumber) => getWeeksRange(foundedDate, weeksNumber)
    }

    for {
      leagueInfoService <- ZIO.service[LeagueInfoServiceZIO]
      season            <- leagueInfoService.currentSeason(leagueId)
      round             <- leagueInfoService.leagueRoundForSeason(leagueId, season)
      list              <- TeamsCreatedSameTimeRequest.execute(leagueId, season, round, range)
    } yield list.map(cstt => {
      val sameTeamRanges = getSeasonAndRoundRanges(cstt.foundedDate)
      CreatedSameTimeTeamExtended(season = sameTeamRanges.season,
        round = sameTeamRanges.round,
        createdSameTimeTeam = cstt)
    })
  }
  
  def compareTwoTeams(teamId1: Long, teamId2: Long): ZIO[CHPPServices & ClickhousePool, HattidError, TeamComparison] = {
    val team1Zio = ZIO.serviceWithZIO[ChppService](_.getTeamById(teamId1))
    val team2Zio = ZIO.serviceWithZIO[ChppService](_.getTeamById(teamId2))
    
    for {
      (team1, team1Details, (team2, teams2Details)) <- team1Zio <&> team2Zio
      comparison                                    <- combine(team1, team1Details, team2, teams2Details)
    } yield comparison
  }
  
  private def combine(team1: Team, team1Details: TeamDetails, team2: Team, team2Details: TeamDetails): ZIO[ClickhousePool, HattidError, TeamComparison] = {
    if (team1.league.leagueId != team2.league.leagueId ||
      team1Details.user.userId == 0 || team2Details.user.userId == 0) {
      ZIO.succeed(TeamComparison.empty())
    } else {
      val teamCreateRanges1 = getSeasonAndRoundRanges(team1.foundedDate)
      val teamCreateRanges2 = getSeasonAndRoundRanges(team2.foundedDate)
      val (fromSeason, fromRound) = getCommonSeasonAndRound(teamCreateRanges1, teamCreateRanges2)

      CompareTeamRankingsRequest.execute(team1.teamId, team2.teamId,
          fromSeason, fromRound)
        .map(_.groupBy(_.teamId))
        .map(map => TeamComparison(
          team1Rankings = map(team1.teamId).sortBy(t => (t.season, t.round)),
          team2Rankings = map(team2.teamId).sortBy(t => (t.season, t.round))
        ))
    }
  }

  private def getCommonSeasonAndRound(ranges1: TeamCreatedRanges, ranges2: TeamCreatedRanges): (Int, Int) = {
    if (ranges1.season == ranges2.season) (ranges1.season, Math.max(ranges1.round, ranges2.round))
    else if (ranges1.season > ranges2.season) (ranges1.season, ranges1.round)
    else (ranges2.season, ranges2.round)
  }

  private def getSeasonAndRoundFromDate(date: Date): (Int, Int) = {
    val season = (date.getTime - firstSeasonFirstDate.getTime) / seasonMs + 1
    val round = ((date.getTime - firstSeasonFirstDate.getTime) % seasonMs) / weekMs + 1
    (season.toInt, round.toInt)
  }

  private def getSeasonAndRoundRanges(date: Date): TeamCreatedRanges = {
    val (season, round) = getSeasonAndRoundFromDate(date)

    val firstDayOfSeasonMs = firstSeasonFirstDate.getTime + (season - 1) * seasonMs
    val firstDayOfSeason = new Date(firstDayOfSeasonMs)

    val firstDayOfNextSeason = new Date(firstDayOfSeasonMs + seasonMs)

    val firstDayOfRoundMs = firstDayOfSeasonMs + (round - 1) * weekMs
    val firstDayOfRound = new Date(firstDayOfRoundMs)

    val firstDayOfNextRound = new Date(firstDayOfRoundMs + weekMs)

    TeamCreatedRanges(
      season = season,
      round = round,
      seasonRange = DatesRange(firstDayOfSeason, firstDayOfNextSeason),
      roundRange = DatesRange(firstDayOfRound, firstDayOfNextRound))
  }

  private def getWeeksRange(date: Date, weeksNumber: Int): DatesRange = {
    val minDate = new Date(date.getTime - weekMs * weeksNumber)
    val maxDate = new Date(date.getTime + weekMs * weeksNumber)

    DatesRange(minDate, maxDate)
  }
}
