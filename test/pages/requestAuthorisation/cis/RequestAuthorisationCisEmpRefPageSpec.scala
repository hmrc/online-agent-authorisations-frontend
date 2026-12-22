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

package pages.requestAuthorisation.cis

import models.UserAnswers
import org.scalatest.OptionValues
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.libs.json.Json

class RequestAuthorisationCisEmpRefPageSpec extends AnyFreeSpec with Matchers with OptionValues {

  private def details(answers: UserAnswers) = answers.data \ "request" \ "clientDetails"

  "RequestAuthorisationCisEmpRefPage" - {

    "must save the parts either side of the first / as taxOffNo and employerRef" in {
      val saved = RequestAuthorisationCisEmpRefPage.set(UserAnswers("id"), "456/AB/12").get
      details(saved).get mustBe Json.obj("taxOffNo" -> "456", "employerRef" -> "AB/12")
    }

    "must give back the reference as typed" in {
      RequestAuthorisationCisEmpRefPage.get(RequestAuthorisationCisEmpRefPage.set(UserAnswers("id"), "456/CD67890").get).value mustBe "456/CD67890"
    }

    "must give nothing unless both parts are saved" in {
      RequestAuthorisationCisEmpRefPage.get(UserAnswers("id")) mustBe None
      RequestAuthorisationCisEmpRefPage.get(UserAnswers("id").set(RequestAuthorisationCisTaxOffNoPage, "123").get) mustBe None
    }
  }
}
