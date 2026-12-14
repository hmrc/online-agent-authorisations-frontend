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
import models.NormalMode
import play.api.libs.json.{JsString}
import play.api.test.Helpers.*

import scala.concurrent.Future

class RequestAuthorisationCtCRNControllerSpec extends CtJourneySpecBase {

  private def url(mode: models.Mode) = ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(mode).url
  private val before = detailsUpTo("ctr") + ("ctKnownFact" -> JsString("crn"))
  private val next   = ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(NormalMode).url

  "RequestAuthorisationCtCRN Controller" - {

    behave like ctQuestionPage(
      pageUrl  = url,
      field    = "crn",
      before   = before,
      valid    = ("5410 0183", JsString("54100183"), next),
      invalid  = Seq(
        None                 -> "Enter the Company Registration Number",
        Some("   ")          -> "Enter the Company Registration Number",
        Some("123456789")    -> "Enter the Company Registration Number in the correct format",
        Some("SC 1234567")   -> "Enter the Company Registration Number in the correct format",
        Some("5410-0183")    -> "Enter the Company Registration Number in the correct format"
      ),
      heading  = "What is the Company Registration Number?",
      previous = ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(NormalMode).url,
      complete = testClientWithCrn
    )

    behave like laterPage(url(NormalMode), before, "54100183")

    "must show the hint" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(before)))

      running(app) {
        contentAsString(get(app, url(NormalMode))) must include("For example, 01234567 or SC123456")
      }
    }

    "must start again at page 1 when the agent chose to give the postcode" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(detailsUpTo("ctr", "ctKnownFact"))))

      running(app) {
        redirectLocation(get(app, url(NormalMode))).value mustEqual ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(NormalMode).url
      }
    }

    "must keep the case as typed" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(before)))

      running(app) {
        status(post(app, url(NormalMode), Some("sc 123456"))) mustEqual SEE_OTHER
        (savedClientDetails(sessionRepository) \ "crn").as[String] mustEqual "sc123456"
      }
    }
  }
}
