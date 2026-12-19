package com.blackmorse.hattid.web.openai.models.tools

import zio.json.JsonDecoder

case class GetLineupsRequest(teamId: Long, count: Int) derives JsonDecoder
