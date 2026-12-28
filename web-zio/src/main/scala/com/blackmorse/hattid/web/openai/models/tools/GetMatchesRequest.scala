package com.blackmorse.hattid.web.openai.models.tools

import zio.json.JsonDecoder

// Arguments of the get_matches tool. matchTypes and limit are null when the model wants all of them
case class GetMatchesRequest(teamId: Long,
                             matchTypes: Option[Seq[String]],
                             status: String,
                             limit: Option[Int]) derives JsonDecoder
