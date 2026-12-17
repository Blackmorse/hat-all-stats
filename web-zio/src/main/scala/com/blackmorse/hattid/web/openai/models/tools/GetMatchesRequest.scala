package com.blackmorse.hattid.web.openai.models.tools

import zio.json.JsonDecoder

case class GetMatchesRequest(teamId: Long) derives JsonDecoder
