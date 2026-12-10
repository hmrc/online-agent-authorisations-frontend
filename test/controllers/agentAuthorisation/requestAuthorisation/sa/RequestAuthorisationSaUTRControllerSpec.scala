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
import controllers.requestAuthorisation.routes as requestRoutes
import controllers.agentAuthorisation.{OaaUrls, SaJourneySpecBase}
import models.{AgentEnrolment, CheckMode, GetItemsResponse, NormalMode, UserAnswers}
import org.mockito.ArgumentMatchers.{any, eq as meq}
import org.mockito.Mockito.{never, verify}
import play.api.libs.json.{JsString, Json}
import play.api.test.Helpers.*
import uk.gov.hmrc.http.{GatewayTimeoutException, UpstreamErrorResponse}

import scala.concurrent.Future

class RequestAuthorisationSaUTRControllerSpec extends SaJourneySpecBase {

  private def url(mode: models.Mode) = saRoutes.RequestAuthorisationSaUTRController.onPageLoad(mode).url
  private val pageUrl = url(NormalMode)

  "RequestAuthorisationSaUTR Controller" - {

    behave like saQuestionPage(
      pageUrl  = url,
      field    = "utr",
      before   = Json.obj(),
      valid    = ("18976 76568", JsString("1897676568"), saRoutes.RequestAuthorisationSaNINeededController.onPageLoad(NormalMode).url),
      invalid  = Seq(
        None                -> "Enter your client’s Unique Taxpayer Reference (UTR)",
        Some("   ")         -> "Enter your client’s Unique Taxpayer Reference (UTR)",
        Some("189767656")   -> "Enter your client’s Unique Taxpayer Reference (UTR) in the correct format",
        Some("18976765681") -> "Enter your client’s Unique Taxpayer Reference (UTR) in the correct format",
        Some("189767656A")  -> "Enter your client’s Unique Taxpayer Reference (UTR) in the correct format"
      ),
      heading  = "What is your client’s Unique Taxpayer Reference (UTR)?",
      previous = requestRoutes.RequestAuthorisationStartController.onPageLoad().url
    )

    "must show the hint and a numeric input" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, None)

      running(app) {
        val content = contentAsString(get(app, pageUrl))

        content must include("This is 10 numbers, for example 12345 67890")
        content must include("""inputmode="numeric"""")
      }
    }

    "must go back to Select service (AC3) when the agent has more than one service" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, None, agentWith(AgentEnrolment.SaAgent, AgentEnrolment.CtAgent))

      running(app) {
        backLink(contentAsString(get(app, pageUrl))) mustBe Some(requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad().url)
      }
    }

    "the 30-request limit" - {

      "must ask for the agent's unsubmitted requests using the agent code from auth" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, None)

        running(app) {
          status(get(app, pageUrl)) mustEqual OK
          verify(connector).getItems(meq(saAgent.agentCode), meq(1), meq(0), meq(30))(any())
        }
      }

      "must load the page with 29 unsubmitted requests" in {

        val (connector, sessionRepository) = mocks(Future.successful(GetItemsResponse(29, Nil)))
        val app = application(connector, sessionRepository, None)

        running(app) {
          status(get(app, pageUrl)) mustEqual OK
        }
      }

      Seq(30, 31).foreach { total =>
        s"must redirect to AC8 with $total unsubmitted requests" in {

          val (connector, sessionRepository) = mocks(Future.successful(GetItemsResponse(total, Nil)))
          val app = application(connector, sessionRepository, None)

          running(app) {
            val result = get(app, pageUrl)

            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual OaaUrls.limitReached
          }
        }
      }

      "must fail, and so show the error page, when the backend returns a 5xx" in {

        val (connector, sessionRepository) = mocks(Future.failed(UpstreamErrorResponse("boom", SERVICE_UNAVAILABLE)))
        val app = application(connector, sessionRepository, None)

        running(app) {
          get(app, pageUrl).failed.futureValue mustBe an[UpstreamErrorResponse]
        }
      }

      "must fail, and so show the error page, when the backend times out" in {

        val (connector, sessionRepository) = mocks(Future.failed(new GatewayTimeoutException("timed out")))
        val app = application(connector, sessionRepository, None)

        running(app) {
          get(app, pageUrl).failed.futureValue mustBe a[GatewayTimeoutException]
        }
      }

      "must not be checked on submit" in {

        val (connector, sessionRepository) = mocks(Future.successful(GetItemsResponse(30, Nil)))
        val app = application(connector, sessionRepository, None)

        running(app) {
          status(post(app, pageUrl, Some("1897676568"))) mustEqual SEE_OTHER
          verify(connector, never()).getItems(any(), any(), any(), any())(any())
        }
      }
    }

    "starting the journey" - {

      "must create the session, with request.service SA, when there is no saved data" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, None)

        running(app) {
          status(post(app, pageUrl, Some("1897676568"))) mustEqual SEE_OTHER

          val saved = savedAnswers(sessionRepository)
          saved.id mustEqual "id"
          saved.data mustEqual Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1897676568")))
        }
      }

      "must not pre-fill, and must drop the other service's details, when request.service is another service" in {

        val other = UserAnswers("id", Json.obj(
          "request" -> Json.obj("service" -> "CT", "clientDetails" -> Json.obj("utr" -> "1111111111", "crn" -> "AB123456")),
          "other"   -> Json.obj("keep" -> true)
        ))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(other))

        running(app) {
          contentAsString(get(app, pageUrl)) must not include "1111111111"

          status(post(app, pageUrl, Some("1897676568"))) mustEqual SEE_OTHER
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1897676568")),
            "other"   -> Json.obj("keep" -> true)
          )
        }
      }

      "must keep the later answers when the UTR is changed" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

        running(app) {
          status(post(app, url(CheckMode), Some("0123456789"))) mustEqual SEE_OTHER
          savedClientDetails(sessionRepository) mustEqual testClient + ("utr" -> JsString("0123456789"))
        }
      }
    }
  }
}
