/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package models

import play.api.libs.json.*

final case class AddItemRequest(
  irAgentRef: String,
  service: String,
  agentOwnRef: Option[String],
  status: Int,
  gwAgentId: String,
  knownFacts: String,
  clientName: String = "",
  authCode: String = "",
  expiryDate: Option[String] = None,
  tryCount: Int = 0,
  batchId: Option[String] = None,
  batchDate: Option[String] = None,
  emailAddress: Option[String],
  channel: Option[String] = None,
  userId: String
)

object AddItemRequest {

  implicit val writes: OWrites[AddItemRequest] =
    Json.configured(JsonConfiguration(optionHandlers = OptionHandlers.WritesNull)).writes[AddItemRequest]
}

final case class AddItemResponse(authReqId: Long) {
  def isDuplicate: Boolean = authReqId == AddItemResponse.Duplicate
}

object AddItemResponse {

  val Duplicate: Long = -1L

  implicit val format: OFormat[AddItemResponse] = Json.format[AddItemResponse]
}
