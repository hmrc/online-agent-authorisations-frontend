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

class RequestAuthorisationSaNINeededControllerSpec extends SaJourneySpecBase {

  private def url(mode: models.Mode) = saRoutes.RequestAuthorisationSaNINeededController.onPageLoad(mode).url
  private val before = detailsUpTo("utr")
  private val cyaUrl = saRoutes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad().url

  "RequestAuthorisationSaNINeeded Controller" - {

    behave like saQuestionPage(
      pageUrl  = url,
      field    = "ninoNeeded",
      before   = before,
      valid    = ("true", JsBoolean(true), saRoutes.RequestAuthorisationSaNIController.onPageLoad(NormalMode).url),
      invalid  = Seq(None -> "Select yes if you know your client’s National Insurance number"),
      heading  = "Do you know your client’s National Insurance number?",
      previous = saRoutes.RequestAuthorisationSaUTRController.onPageLoad(NormalMode).url,
      complete = testClientWithNino
    )

    behave like laterPage(url(NormalMode), before, "false")

    "must skip the National Insurance number page when the agent does not know it" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(before)))

      running(app) {
        redirectLocation(post(app, url(NormalMode), Some("false"))).value mustEqual saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode).url
      }
    }

    "must clear any saved National Insurance number when changed to No" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(testClientWithNino)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("false"))).value mustEqual cyaUrl
        savedClientDetails(sessionRepository) mustEqual testClient
      }
    }

    "must ask for the National Insurance number in Check mode when changed to Yes" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("true"))).value mustEqual saRoutes.RequestAuthorisationSaNIController.onPageLoad(CheckMode).url
      }
    }
  }
}
