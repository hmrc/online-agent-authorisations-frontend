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
import play.api.libs.json.JsBoolean
import play.api.test.Helpers.*

import scala.concurrent.Future

class RequestAuthorisationSaRefNeededControllerSpec extends SaJourneySpecBase {

  private def url(mode: models.Mode) = saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(mode).url
  private val before = detailsUpTo("utr", "ninoNeeded", "abroad", "postCode")
  private val cyaUrl = saRoutes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad().url

  "RequestAuthorisationSaRefNeeded Controller" - {

    behave like saQuestionPage(
      pageUrl  = url,
      field    = "refNeeded",
      before   = before,
      valid    = ("true", JsBoolean(true), saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(NormalMode).url),
      invalid  = Seq(None -> "Select yes if you want to add your own reference for this client"),
      heading  = "Do you want to add your own reference for this client?",
      previous = saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "true")

    "must go back to Lives abroad? when the client lives abroad" in {

      val abroad = detailsUpTo("utr", "ninoNeeded") + ("abroad" -> JsBoolean(true))

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(abroad)))

      running(app) {
        backLink(contentAsString(get(app, url(NormalMode)))) mustBe Some(saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode).url)
      }
    }

    "must go to Check your answers, and clear any saved reference, when the agent does not want one" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

      running(app) {
        val result = post(app, url(NormalMode), Some("false"))

        redirectLocation(result).value mustEqual cyaUrl
        savedClientDetails(sessionRepository) mustEqual testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))
      }
    }

    "must ask for the reference in Check mode when changed to Yes and there is no reference" in {

      val noRef = testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(noRef)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("true"))).value mustEqual saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(CheckMode).url
      }
    }
  }
}
