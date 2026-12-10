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

package models.requestAuthorisation

import models.AgentService
import play.api.libs.json.{Json, OFormat}

/** One client detail to show on the Request added page, e.g. the UTR. `labelKey` is a messages key. */
final case class ClientIdentifier(labelKey: String, value: String)

object ClientIdentifier {
  implicit val format: OFormat[ClientIdentifier] = Json.format[ClientIdentifier]
}

/**
 * What the shared Request added page shows, saved by each journey's Check your answers page
 * once the request has been added. Each journey picks which client details to show.
 */
final case class RequestAdded(
  service: AgentService,
  identifiers: Seq[ClientIdentifier],
  clientRef: Option[String]
)

object RequestAdded {
  implicit val format: OFormat[RequestAdded] = Json.format[RequestAdded]
}
