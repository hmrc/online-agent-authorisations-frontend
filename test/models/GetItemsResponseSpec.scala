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
import pages.RequestServicePage
import play.api.libs.json.{JsError, Json}

class GetItemsResponseSpec extends AnyFreeSpec with Matchers {

  "GetItemsResponse (JSON)" - {

    "must read the total and the requests" in {
      Json.obj(
        "totalItems" -> 2,
        "requests"   -> Json.arr(Json.obj("authReqId" -> 42, "service" -> "SA", "status" -> 1))
      ).as[GetItemsResponse] mustBe GetItemsResponse(2, Seq(AuthRequestItem(42, "SA", 1)))
    }

    "must write the total and the requests" in {
      Json.toJson(GetItemsResponse(0, Nil)) mustBe Json.obj("totalItems" -> 0, "requests" -> Json.arr())
    }

    "must fail to read when totalItems is missing" in {
      Json.obj("requests" -> Json.arr()).validate[GetItemsResponse] mustBe a[JsError]
    }

    "must use 1 for unsubmitted" in {
      GetItemsResponse.Unsubmitted mustBe 1
    }
  }

  "RequestServicePage" - {

    "must save the service at request.service" in {
      UserAnswers("id").set(RequestServicePage, AgentService.CT).get.data mustBe Json.obj("request" -> Json.obj("service" -> "CT"))
    }
  }
}
