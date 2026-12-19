package com.blackmorse.hattid.web.openai.models

import chpp.commonmodels.MatchType
import chpp.matches.models.{Match, Matches}
import com.blackmorse.hattid.web.openai.models.tools.GetMatchesRequest
import zio.json.JsonEncoder

import java.text.SimpleDateFormat
import java.util.{Date, TimeZone}

// A match of the get_matches tool output, with readable types instead of CHPP ids
case class ToolMatch(matchId: Long,
                     date: String,
                     matchType: String,
                     status: String,
                     homeTeamId: Long,
                     homeTeamName: String,
                     awayTeamId: Long,
                     awayTeamName: String,
                     homeGoals: Option[Int],
                     awayGoals: Option[Int],
                     cup: Option[String]) derives JsonEncoder

case class ToolMatches(teamId: Long,
                       teamName: String,
                       currentTime: String,
                       matches: Seq[ToolMatch]) derives JsonEncoder

object ToolMatches {
  import MatchType.*

  // Several CHPP types are merged into one, so the model gets a short and stable list.
  // Youth types are absent because the tool loads senior matches only
  private val matchTypeGroups: Seq[(String, Set[MatchType.Value])] = Seq(
    "league" -> Set(LEAGUE_MATCH),
    "qualification" -> Set(QUALIFICATION_MATCH),
    "cup" -> Set(CUP_MATCH),
    "friendly" -> Set(FRIENDLY_NORMAL, FRIENDLY_CUP, INTERNATIONAL_FRIENDLY_NORMAL, INTERNATIONAL_FRIENDLY_CUP),
    "masters" -> Set(HATTRICK_MASTERS),
    "national_team" -> Set(NATIONAL_TEAMS_NORMAL, NATIONAL_TEAMS_CUP, NATIONAL_TEAMS_FRIENDLY),
    "tournament" -> Set(TOURNAMENT_LEAGUE, TOURNAMENT_PLAYOFF, SINGLE_MATCH, LADDER_MATCH),
    "preparation" -> Set(PREPARATION_MATCH),
  )

  val matchTypeNames: Seq[String] = matchTypeGroups.map(_._1)

  val statusFilters: Seq[String] = Seq("played", "upcoming", "all")

  private def matchTypeName(matchType: MatchType.Value): String =
    matchTypeGroups.collectFirst { case (name, types) if types.contains(matchType) => name }.getOrElse("other")

  private def statusName(status: String): String = status match {
    case "FINISHED" => "played"
    case "UPCOMING" => "upcoming"
    case "ONGOING" => "ongoing"
    case other => other.toLowerCase
  }

  // CupLevel: 1 national (divisional) cup, 2 challenger cup, 3 consolation cup.
  // CupLevelIndex tells the challenger cups apart: 1 emerald, 2 ruby, 3 sapphire
  private def cupName(m: Match): Option[String] =
    if (m.matchType != CUP_MATCH) None
    else Some((m.cupLevel, m.cupLevelIndex) match {
      case (1, _) => "national cup"
      case (2, 1) => "emerald challenger cup"
      case (2, 2) => "ruby challenger cup"
      case (2, 3) => "sapphire challenger cup"
      case (2, _) => "challenger cup"
      case (3, _) => "consolation cup"
      case (level, index) => s"cup level $level, index $index"
    })

  // CHPP dates are parsed as CET (BaseXmlMapper), so they are formatted back in the same zone
  private def formatDate(date: Date): String = {
    val format = new SimpleDateFormat("yyyy-MM-dd HH:mm")
    format.setTimeZone(TimeZone.getTimeZone("CET"))
    format.format(date)
  }

  private def toToolMatch(m: Match): ToolMatch =
    ToolMatch(
      matchId = m.matchId,
      date = formatDate(m.matchDate),
      matchType = matchTypeName(m.matchType),
      status = statusName(m.status),
      homeTeamId = m.homeTeam.homeTeamId,
      homeTeamName = m.homeTeam.homeTeamName,
      awayTeamId = m.awayTeam.awayTeamId,
      awayTeamName = m.awayTeam.awayTeamName,
      homeGoals = m.homeGoals,
      awayGoals = m.awayGoals,
      cup = cupName(m)
    )

  // Filters the CHPP match list by the tool arguments. Left is an error message for the model
  def fromChpp(matches: Matches, request: GetMatchesRequest, now: Date): Either[String, ToolMatches] = {
    val unknownTypes = request.matchTypes.getOrElse(Seq()).filterNot(matchTypeNames.contains)
    if (unknownTypes.nonEmpty) Left(s"Unknown match types: ${unknownTypes.mkString(", ")}. Known: ${matchTypeNames.mkString(", ")}")
    else if (!statusFilters.contains(request.status)) Left(s"Unknown status: ${request.status}. Known: ${statusFilters.mkString(", ")}")
    else if (request.limit.exists(_ < 1)) Left("limit must be positive")
    else {
      val selectedTypes = request.matchTypes.filter(_.nonEmpty).map(_.toSet)
      val ofTypes = matches.team.matchList
        .filter(m => selectedTypes.forall(_.contains(matchTypeName(m.matchType))))

      def limited(list: Seq[Match]) = request.limit.fold(list)(list.take)

      val played = limited(ofTypes.filter(_.status == "FINISHED").sortBy(_.matchDate).reverse)
      val upcoming = limited(ofTypes.filterNot(_.status == "FINISHED").sortBy(_.matchDate))

      val selected = request.status match {
        case "played" => played
        case "upcoming" => upcoming
        case _ => upcoming ++ played
      }

      Right(ToolMatches(
        teamId = matches.team.teamId,
        teamName = matches.team.teamName,
        currentTime = formatDate(now),
        matches = selected.map(toToolMatch)))
    }
  }
}
