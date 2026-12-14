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

package controllers.agentAuthorisation.requestAuthorisation.ct

import controllers.requestAuthorisation.ct.routes as ctRoutes
import controllers.agentAuthorisation.CtJourneySpecBase
import models.{CheckMode, NormalMode}
import play.api.libs.json.{JsBoolean, JsString}
import play.api.test.Helpers.*

import scala.concurrent.Future

class RequestAuthorisationCtRefNeededControllerSpec extends CtJourneySpecBase {

  private def url(mode: models.Mode) = ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(mode).url
  private val before = detailsUpTo("ctr", "ctKnownFact", "postCode")
  private val cyaUrl = ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad().url

  "RequestAuthorisationCtRefNeeded Controller" - {

    behave like ctQuestionPage(
      pageUrl  = url,
      field    = "refNeeded",
      before   = before,
      valid    = ("true", JsBoolean(true), ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(NormalMode).url),
      invalid  = Seq(None -> "Select yes if you want to add your own reference for this client"),
      heading  = "Do you want to add your own reference for this client?",
      previous = ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "true")

    "must go back to Which of these can you give us? when the company is registered abroad" in {

      val abroad = detailsUpTo("ctr") + ("ctKnownFact" -> JsString("abroad"))

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(abroad)))

      running(app) {
        backLink(contentAsString(get(app, url(NormalMode)))) mustBe Some(ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(NormalMode).url)
      }
    }

    "must go to Check your answers, and clear any saved reference, when the agent does not want one" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

      running(app) {
        val result = post(app, url(NormalMode), Some("false"))

        redirectLocation(result).value mustEqual cyaUrl
        savedClientDetails(sessionRepository) mustEqual testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))
      }
    }

    "must ask for the reference in Check mode when changed to Yes and there is no reference" in {

      val noRef = testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(noRef)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("true"))).value mustEqual ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(CheckMode).url
      }
    }
  }
}
