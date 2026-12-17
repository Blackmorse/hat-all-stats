package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.JsonEncoder

case class Tool(`type`: String, name: String, description: String, parameters: Parameters, strict: Boolean) derives JsonEncoder

case class Parameters(`type`: String,
                      properties: Map[String, Property],
                      required: Seq[String],
                      additionalProperties: Boolean) derives JsonEncoder

object Parameters {
  // Strict mode requires every property to be listed in `required` and `additionalProperties` to be false
  def strictObject(properties: (String, Property)*): Parameters =
    Parameters(
      `type` = "object",
      properties = properties.toMap,
      required = properties.map(_._1),
      additionalProperties = false
    )
}

case class Property(`type`: String, description: String) derives JsonEncoder

enum Tools(val tool: Tool):
  case GetHattrickRules extends Tools(
    Tool(
      `type` = "function",
      name = "get_hattrick_rules",
      description = "Search indexed text in the full Hattrick manual (rules)",
      parameters = Parameters.strictObject(
        "query" -> Property(
          `type` = "string",
          description = "Natural-language search query"
        )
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
      description = "Get the last played and the upcoming league matches of any team by its id",
      parameters = Parameters.strictObject(
        "teamId" -> Property(
          `type` = "integer",
          description = "Team id"
        )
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
        "matchId" -> Property(
          `type` = "integer",
          description = "Match id"
        )
      ),
      strict = true
    )
  )
