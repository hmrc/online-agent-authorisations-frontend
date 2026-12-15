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
import models.NormalMode
import play.api.libs.json.{JsString}
import play.api.test.Helpers.*

import scala.concurrent.Future

class RequestAuthorisationPayeAORefControllerSpec extends PayeJourneySpecBase {

  private def url(mode: models.Mode) = payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(mode).url
  private val before = detailsUpTo("taxOffNo", "employerRef")
  private val next   = payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(NormalMode).url

  "RequestAuthorisationPayeAORef Controller" - {

    behave like payeQuestionPage(
      pageUrl  = url,
      field    = "acctOffRef",
      before   = before,
      valid    = ("123PA 0012 3456", JsString("123PA00123456"), next),
      invalid  = Seq(
        None                 -> "Enter the Accounts Office reference",
        Some("   ")          -> "Enter the Accounts Office reference",
        Some("12PA00123456") -> "Enter the Accounts Office reference in the correct format",
        Some("123PA001234567") -> "Enter the Accounts Office reference in the correct format",
        Some("123P400123456") -> "Enter the Accounts Office reference in the correct format"
      ),
      heading  = "What is the Accounts Office reference?",
      previous = payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(NormalMode).url,
    )

    behave like laterPage(url(NormalMode), before, "123PA00123456")

    "must show the hint" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(payeAnswers(before)))

      running(app) {
        contentAsString(get(app, url(NormalMode))) must include("For example, 123PA 0004 5678")
      }
    }

    "must keep the case as typed" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(payeAnswers(before)))

      running(app) {
        status(post(app, url(NormalMode), Some("123pa 0012 3456"))) mustEqual SEE_OTHER
        (savedClientDetails(sessionRepository) \ "acctOffRef").as[String] mustEqual "123pa00123456"
      }
    }
  }
}
