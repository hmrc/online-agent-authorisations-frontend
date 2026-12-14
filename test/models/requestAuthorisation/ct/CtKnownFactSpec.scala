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

package models.requestAuthorisation.ct

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.libs.json.{JsError, JsString, Json}

class CtKnownFactSpec extends AnyFreeSpec with Matchers {

  "CtKnownFact" - {

    Seq(CtKnownFact.Crn -> "crn", CtKnownFact.Postcode -> "postCode", CtKnownFact.Abroad -> "abroad").foreach { case (fact, code) =>
      s"must be saved and read as $code" in {
        Json.toJson(fact) mustBe JsString(code)
        JsString(code).as[CtKnownFact] mustBe fact
      }
    }

    "must not be read from anything else" in {
      JsString("both").validate[CtKnownFact] mustBe a[JsError]
    }
  }
}
