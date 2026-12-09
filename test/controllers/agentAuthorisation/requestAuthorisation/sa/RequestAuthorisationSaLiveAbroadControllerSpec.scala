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

package controllers.agentAuthorisation.requestAuthorisation.sa

import controllers.requestAuthorisation.sa.routes as saRoutes
import controllers.agentAuthorisation.SaJourneySpecBase
import models.{CheckMode, NormalMode}
import play.api.libs.json.{JsBoolean, Json}
import play.api.test.Helpers.*


class RequestAuthorisationSaLiveAbroadControllerSpec extends SaJourneySpecBase {

  private def url(mode: models.Mode) = saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(mode).url
  private val before = detailsUpTo("utr", "ninoNeeded")

  "RequestAuthorisationSaLiveAbroad Controller" - {

    behave like saQuestionPage(
      pageUrl  = url,
      field    = "abroad",
      before   = before,
      valid    = ("false", JsBoolean(false), saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(NormalMode).url),
      invalid  = Seq(
        None          -> "Select yes if your client lives abroad",
        Some("maybe") -> "Select yes if your client lives abroad"
      ),
      heading  = "Does your client live abroad?",
      previous = saRoutes.RequestAuthorisationSaNINeededController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "true")

    "must go to Add your own reference, and clear any saved postcode, when the client lives abroad" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(detailsUpTo("utr", "ninoNeeded", "abroad", "postCode"))))

      running(app) {
        val result = post(app, url(NormalMode), Some("true"))

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(NormalMode).url
        savedClientDetails(sessionRepository) mustEqual Json.obj("utr" -> "1897676568", "ninoNeeded" -> false, "abroad" -> true)
      }
    }

    "must ask for the postcode in Check mode when changed to No and there is no postcode" in {

      val abroad = testClient - "postCode" + ("abroad" -> JsBoolean(true))

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(abroad)))

      running(app) {
        val result = post(app, url(CheckMode), Some("false"))

        redirectLocation(result).value mustEqual saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(CheckMode).url
      }
    }
  }
}
