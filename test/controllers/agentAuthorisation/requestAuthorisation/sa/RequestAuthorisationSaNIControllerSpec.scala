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
import models.NormalMode
import play.api.libs.json.{JsBoolean, JsString}
import play.api.test.Helpers.*

import scala.concurrent.Future

class RequestAuthorisationSaNIControllerSpec extends SaJourneySpecBase {

  private def url(mode: models.Mode) = saRoutes.RequestAuthorisationSaNIController.onPageLoad(mode).url
  private val before = detailsUpTo("utr") + ("ninoNeeded" -> JsBoolean(true))
  private val next   = saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode).url

  "RequestAuthorisationSaNI Controller" - {

    behave like saQuestionPage(
      pageUrl  = url,
      field    = "nino",
      before   = before,
      valid    = ("QQ 12 34 56 C", JsString("QQ123456C"), next),
      invalid  = Seq(
        None                 -> "Enter your client’s National Insurance number",
        Some("   ")          -> "Enter your client’s National Insurance number",
        Some("QQ12 34")      -> "Enter a National Insurance number in the correct format",
        Some("QQ12345678C")  -> "Enter a National Insurance number in the correct format",
        Some("QQ 12 34 56!") -> "Enter a National Insurance number in the correct format"
      ),
      heading  = "What is your client’s National Insurance number?",
      previous = saRoutes.RequestAuthorisationSaNINeededController.onPageLoad(NormalMode).url,
      complete = testClientWithNino
    )

    behave like laterPage(url(NormalMode), before, "QQ123456C")

    "must show the hint" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(before)))

      running(app) {
        contentAsString(get(app, url(NormalMode))) must include("For example, QQ 12 34 56 C")
      }
    }

    "must start again at page 1 when the agent said they do not know it" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(detailsUpTo("utr", "ninoNeeded"))))

      running(app) {
        redirectLocation(get(app, url(NormalMode))).value mustEqual saRoutes.RequestAuthorisationSaUTRController.onPageLoad(NormalMode).url
      }
    }

    "must keep the case as typed" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(before)))

      running(app) {
        status(post(app, url(NormalMode), Some("qq 12 34 56 c"))) mustEqual SEE_OTHER
        (savedClientDetails(sessionRepository) \ "nino").as[String] mustEqual "qq123456c"
      }
    }
  }
}
