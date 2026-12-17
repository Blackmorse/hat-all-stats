package com.blackmorse.hattid.web.openai.models.openaiapi

import zio.json.*
import zio.json.internal.Write

sealed trait InputMessage

object InputMessage:
  given JsonEncoder[InputMessage] = new JsonEncoder[InputMessage]:
    override def unsafeEncode(a: InputMessage, indent: Option[Int], out: Write): Unit =
      a match
        case msg: EasyInputMessage => JsonEncoder[EasyInputMessage].unsafeEncode(msg, indent, out)
        case msg: FunctionCallOutput => JsonEncoder[FunctionCallOutput].unsafeEncode(msg, indent, out)

case class EasyInputMessage(content: String, role: String) extends InputMessage derives JsonEncoder

case class FunctionCallOutput(call_id: String, output: String, `type`: String = "function_call_output") extends InputMessage derives JsonEncoder
