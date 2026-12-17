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
import play.api.libs.json.{JsBoolean, JsString}
import play.api.test.Helpers.*


class RequestAuthorisationPayeClientRefControllerSpec extends PayeJourneySpecBase {

  private def url(mode: models.Mode) = payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(mode).url
  private val before = detailsUpTo("taxOffNo", "employerRef", "acctOffRef", "refNeeded")
  private val formatError = "Your reference must be 20 characters or fewer and only use letters, numbers, spaces and . - / ( ) ' & ,"

  "RequestAuthorisationPayeClientRef Controller" - {

    behave like payeQuestionPage(
      pageUrl  = url,
      field    = "clientRef",
      before   = before,
      valid    = (" Joe PAYE ", JsString("Joe PAYE"), payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad().url),
      invalid  = Seq(
        None                          -> "Enter your reference for this client",
        Some("Joe@SA")                -> formatError,
        Some("123456789012345678901") -> formatError
      ),
      heading  = "What is your reference for this client?",
      previous = payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "Joe PAYE")

    "must redirect to page 1 when the agent does not want a reference" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(payeAnswers(before + ("refNeeded" -> JsBoolean(false)))))

      running(app) {
        redirectLocation(get(app, url(NormalMode))).value mustEqual payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(NormalMode).url
      }
    }

    Seq("Joe Bloggs", "A.B-C/D(E)'F&G,H", "12345678901234567890").foreach { value =>
      s"must accept '$value', keeping spaces and case" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(before)))

        running(app) {
          status(post(app, url(NormalMode), Some(value))) mustEqual SEE_OTHER
          (savedClientDetails(sessionRepository) \ "clientRef").as[String] mustEqual value
        }
      }
    }
  }
}
