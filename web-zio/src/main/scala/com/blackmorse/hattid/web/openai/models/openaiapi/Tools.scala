package com.blackmorse.hattid.web.openai.models.openaiapi

import com.blackmorse.hattid.web.openai.models.{ToolLineups, ToolMatches}
import zio.json.JsonEncoder
import zio.json.ast.Json

import scala.collection.immutable.ListMap

case class Tool(`type`: String, name: String, description: String, parameters: Parameters, strict: Boolean) derives JsonEncoder

case class Parameters(`type`: String,
                      properties: ListMap[String, Property],
                      required: Seq[String],
                      additionalProperties: Boolean) derives JsonEncoder

object Parameters {
  // Strict mode requires every property to be listed in `required` and `additionalProperties` to be false.
  // Optional parameters are expressed as nullable types instead
  def strictObject(properties: (String, Property)*): Parameters =
    Parameters(
      `type` = "object",
      properties = ListMap(properties*),
      required = properties.map(_._1),
      additionalProperties = false
    )
}

case class Items(`type`: String, `enum`: Seq[String]) derives JsonEncoder

// `type` is a JSON string, or an array such as ["integer", "null"] for nullable (optional) parameters.
// None fields are omitted from the JSON
case class Property(`type`: Json,
                    description: String,
                    `enum`: Option[Seq[String]] = None,
                    items: Option[Items] = None) derives JsonEncoder

object Property {
  private def nullable(name: String) = Json.Arr(Json.Str(name), Json.Str("null"))

  def string(description: String): Property = Property(Json.Str("string"), description)

  def integer(description: String): Property = Property(Json.Str("integer"), description)

  def nullableInteger(description: String): Property = Property(nullable("integer"), description)

  def stringEnum(description: String, values: Seq[String]): Property =
    Property(Json.Str("string"), description, `enum` = Some(values))

  def nullableEnumArray(description: String, values: Seq[String]): Property =
    Property(nullable("array"), description, items = Some(Items("string", values)))
}

enum Tools(val tool: Tool):
  case GetHattrickRules extends Tools(
    Tool(
      `type` = "function",
      name = "get_hattrick_rules",
      description = "Search indexed text in the full Hattrick manual (rules)",
      parameters = Parameters.strictObject(
        "query" -> Property.string("Natural-language search query")
      ),
      strict = true
    )
  )

  case GetPlayers extends Tools(
    Tool(
      `type` = "function",
      name = "get_players",
      description = "Get all players of the user's team",
      parameters = Parameters.strictObject(),
      strict = true
    )
  )

  case GetMatches extends Tools(
    Tool(
      `type` = "function",
      name = "get_matches",
      description = "Get the matches of any team by its id: the recently played ones and all upcoming ones that are " +
        "already scheduled, of all match types (league, cup, friendlies, ...). Upcoming matches come soonest first, " +
        "played ones newest first. For the next match use status \"upcoming\" with limit 1. " +
        "To find a match against some team, look for it among the opponents of the upcoming (or played) matches. " +
        "Dates are in Hattrick time (CET), `currentTime` in the result is the time of the request",
      parameters = Parameters.strictObject(
        "teamId" -> Property.integer("Team id"),
        "matchTypes" -> Property.nullableEnumArray(
          "Match types to return, null for all types",
          ToolMatches.matchTypeNames),
        "status" -> Property.stringEnum(
          "\"played\" for finished matches, \"upcoming\" for scheduled and ongoing ones, \"all\" for both",
          ToolMatches.statusFilters),
        "limit" -> Property.nullableInteger(
          "Maximum number of played and of upcoming matches to return (each), null for no limit")
      ),
      strict = true
    )
  )

  case GetLineups extends Tools(
    Tool(
      `type` = "function",
      name = "get_lineups",
      description = "Get the last league and cup matches of any team by its id, newest first, from Hattid's database. " +
        "Per match: formation, tactic, tactic skill and sector ratings of both teams, the score, the starting lineup " +
        "with positions, star ratings and minutes, and the substitutes who came on. Use it to see how a team usually " +
        "lines up and plays, e.g. to prepare for a match against it. Sector ratings are Hattrick levels: " +
        "1.0 = disastrous (very low), 20.0 = divine (very low), the fractions .25/.5/.75 are the low/high/very high " +
        "sublevels. Friendlies are not included, and a match appears only after Hattid has loaded its round " +
        "(usually within a day), so the latest match can be missing: compare with get_matches. " +
        "Individual orders of the players are not available",
      parameters = Parameters.strictObject(
        "teamId" -> Property.integer("Team id"),
        "count" -> Property.integer(s"Number of matches, from 1 to ${ToolLineups.maxCount}")
      ),
      strict = true
    )
  )

  case GetMatchDetails extends Tools(
    Tool(
      `type` = "function",
      name = "get_match_details",
      description = "Get details and ratings of an already played match. Works only for past matches, future matches return an error",
      parameters = Parameters.strictObject(
        "matchId" -> Property.integer("Match id")
      ),
      strict = true
    )
  )
