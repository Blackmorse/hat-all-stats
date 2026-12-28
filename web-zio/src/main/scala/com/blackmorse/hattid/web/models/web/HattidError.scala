package com.blackmorse.hattid.web.models.web

sealed trait HattidError {
}

case class BadGatewayError(description: String) extends HattidError

case class BadRequestError(description: String) extends HattidError

case class NotFoundError(entityType: String,
                         entityId: String,
                         description: String) extends HattidError

case class TeamNotFoundError(teamId: Long) extends HattidError
  
case class DbError(dbException: Throwable) extends HattidError

case class HattidInternalError(description: String) extends HattidError

case class SqlInjectionError() extends HattidError

case class OauthError(exception: Throwable) extends HattidError

case object OauthRequestTokenDoesntExist extends HattidError

// Network, status or decoding failure while talking to the Buy Me a Coffee API
case class BuyMeCoffeeError(description: String) extends HattidError

sealed trait ExternalOpenAiError extends HattidError

// Network or decoding failure while talking to OpenAI
case class OpenAIError(throwable: Throwable) extends ExternalOpenAiError

// OpenAI answered with a non-2xx status. `message` is the error message from OpenAI's response body
case class OpenAIApiError(status: Int, message: String) extends ExternalOpenAiError

case object OpenAITimeoutError extends ExternalOpenAiError

case class NotValidAnswerFromOpenAI(description: String) extends ExternalOpenAiError

object NotFoundError {
  val PLAYER: String = "PLAYER"
  val TEAM: String = "TEAM"
  val LEAGUE: String = "COUNTRY"
  val DIVISION_LEVEL: String = "DIVISION_LEVEL"
  val LEAGUE_UNIT: String = "LEAGUE"
  val MATCH: String = "MATCH"
}
