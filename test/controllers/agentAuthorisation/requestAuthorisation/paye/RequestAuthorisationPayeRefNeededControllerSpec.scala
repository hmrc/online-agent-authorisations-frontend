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

package controllers.agentAuthorisation.requestAuthorisation.paye

import controllers.requestAuthorisation.paye.routes as payeRoutes
import controllers.agentAuthorisation.PayeJourneySpecBase
import models.{CheckMode, NormalMode}
import play.api.libs.json.JsBoolean
import play.api.test.Helpers.*


class RequestAuthorisationPayeRefNeededControllerSpec extends PayeJourneySpecBase {

  private def url(mode: models.Mode) = payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(mode).url
  private val before = detailsUpTo("taxOffNo", "employerRef", "acctOffRef")
  private val cyaUrl = payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad().url

  "RequestAuthorisationPayeRefNeeded Controller" - {

    behave like payeQuestionPage(
      pageUrl  = url,
      field    = "refNeeded",
      before   = before,
      valid    = ("true", JsBoolean(true), payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(NormalMode).url),
      invalid  = Seq(None -> "Select yes if you want to add your own reference for this client"),
      heading  = "Do you want to add your own reference for this client?",
      previous = payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "true")

    "must go to Check your answers, and clear any saved reference, when the agent does not want one" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

      running(app) {
        val result = post(app, url(NormalMode), Some("false"))

        redirectLocation(result).value mustEqual cyaUrl
        savedClientDetails(sessionRepository) mustEqual testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))
      }
    }

    "must ask for the reference in Check mode when changed to Yes and there is no reference" in {

      val noRef = testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(payeAnswers(noRef)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("true"))).value mustEqual payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(CheckMode).url
      }
    }
  }
}
