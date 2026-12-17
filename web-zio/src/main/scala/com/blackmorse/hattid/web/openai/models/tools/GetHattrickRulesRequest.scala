package com.blackmorse.hattid.web.openai.models.tools

import zio.json.JsonDecoder

case class GetHattrickRulesRequest(query: String) derives JsonDecoder
