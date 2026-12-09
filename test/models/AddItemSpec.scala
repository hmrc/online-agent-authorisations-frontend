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

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.libs.json.Json

class AddItemSpec extends AnyFreeSpec with Matchers {

  "AddItemRequest" - {

    "must write every field, with empty options as null" in {
      val request = AddItemRequest(
        irAgentRef   = "SA0001",
        service      = "SA",
        agentOwnRef  = None,
        status       = 1,
        gwAgentId    = "V3264H",
        knownFacts   = "UTR^1897676568|NINO^|POSTCODE^|ABROADSIGNAL^Y|",
        emailAddress = None,
        userId       = "cred-123"
      )

      Json.toJson(request) mustBe Json.parse(
        """{ "irAgentRef": "SA0001", "service": "SA", "agentOwnRef": null, "status": 1, "gwAgentId": "V3264H",
          |  "knownFacts": "UTR^1897676568|NINO^|POSTCODE^|ABROADSIGNAL^Y|", "clientName": "", "authCode": "", "expiryDate": null,
          |  "tryCount": 0, "batchId": null, "batchDate": null, "emailAddress": null, "channel": null, "userId": "cred-123" }""".stripMargin
      )
    }
  }

  "AddItemResponse" - {

    "must read the request ID" in {
      Json.parse("""{ "authReqId": 42 }""").as[AddItemResponse] mustBe AddItemResponse(42)
    }

    "must be a duplicate only for -1" in {
      AddItemResponse(-1).isDuplicate mustBe true
      AddItemResponse(42).isDuplicate mustBe false
    }
  }
}
