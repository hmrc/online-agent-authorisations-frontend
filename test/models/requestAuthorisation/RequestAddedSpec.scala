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
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.libs.json.Json

class RequestAddedSpec extends AnyFreeSpec with Matchers {

  "RequestAdded" - {

    "must write and read back, leaving out a missing reference" in {

      val added = RequestAdded(AgentService.SA, Seq(ClientIdentifier("label", "1897676568")), None)
      val json  = Json.toJson(added)

      json mustEqual Json.obj("service" -> "SA", "identifiers" -> Json.arr(Json.obj("labelKey" -> "label", "value" -> "1897676568")))
      json.as[RequestAdded] mustEqual added
    }
  }
}
