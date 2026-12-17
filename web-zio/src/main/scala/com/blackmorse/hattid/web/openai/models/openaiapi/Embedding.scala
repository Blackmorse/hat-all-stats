package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.{JsonDecoder, JsonEncoder}

case class EmbeddingRequest(model: String, input: String, encoding_format: String) derives JsonEncoder

case class EmbeddingResponse(data: Seq[EmbeddingsData]) derives JsonDecoder

case class EmbeddingsData(embedding: Seq[Float]) derives JsonDecoder
