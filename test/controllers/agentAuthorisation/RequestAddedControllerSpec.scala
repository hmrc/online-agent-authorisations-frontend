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

package controllers.agentAuthorisation

import base.SpecBase
import models.AgentService
import models.requestAuthorisation.{ClientIdentifier, RequestAdded}
import pages.requestAuthorisation.RequestAddedPage
import play.api.test.FakeRequest
import play.api.test.Helpers.*

class RequestAddedControllerSpec extends SpecBase {

  private lazy val pageUrl = controllers.requestAuthorisation.routes.RequestAddedController.onPageLoad().url

  private val saAdded = RequestAdded(
    service     = AgentService.SA,
    identifiers = Seq(
      ClientIdentifier("requestAuthorisationSaUTR.checkYourAnswersLabel", "1897676568"),
      ClientIdentifier("requestAuthorisationSaNI.checkYourAnswersLabel", "QQ123456C")
    ),
    clientRef   = Some("Joe SA")
  )

  "RequestAdded Controller" - {

    "must show the panel, the details that were added, the next steps and the links" in {

      val answers = emptyUserAnswers.set(RequestAddedPage, saAdded).success.value
      val application = applicationBuilder(userAnswers = Some(answers)).build()

      running(application) {
        val result  = route(application, FakeRequest(GET, pageUrl)).value
        val content = contentAsString(result)

        status(result) mustEqual OK
        content must include("govuk-panel--confirmation")
        content must include("Request added")
        content must include("Your Self Assessment request has been added to your unsubmitted requests")
        content must include("Unique Taxpayer Reference (UTR)")
        content must include("1897676568")
        content must include("National Insurance number")
        content must include("QQ123456C")
        content must include("Your reference")
        content must include("Joe SA")
        content must include("What happens next")
        content must include(s"""href="${OaaUrls.unsubmittedRequests}"""")
        content must include(s"""href="${controllers.requestAuthorisation.routes.RequestAuthorisationStartController.onPageLoad().url}"""")
        content must include(s"""href="${controllers.routes.AuthorisationsController.onPageLoad().url}"""")
        content must include("""id="print-link"""")
        content must not include "govuk-back-link"
      }
    }

    "must use the service's own name and leave out the reference row when there is no reference" in {

      val ctAdded = RequestAdded(AgentService.CT, Seq(ClientIdentifier("requestAdded.service", "1234567890")), None)
      val answers = emptyUserAnswers.set(RequestAddedPage, ctAdded).success.value
      val application = applicationBuilder(userAnswers = Some(answers)).build()

      running(application) {
        val content = contentAsString(route(application, FakeRequest(GET, pageUrl)).value)

        content must include("Your Corporation Tax request has been added to your unsubmitted requests")
        content must not include "Your reference"
      }
    }

    "must go to the Authorise a client page when nothing was just added" in {

      Seq(None, Some(emptyUserAnswers)).foreach { userAnswers =>
        val application = applicationBuilder(userAnswers = userAnswers).build()

        running(application) {
          val result = route(application, FakeRequest(GET, pageUrl)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.AuthorisationsController.onPageLoad().url
        }
      }
    }
  }
}
