package com.blackmorse.hattid.web.openai.models.tools

import zio.json.JsonDecoder

case class GetMatchDetailsRequest(matchId: Long) derives JsonDecoder
