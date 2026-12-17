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
import controllers.requestAuthorisation.routes as requestRoutes
import controllers.agentAuthorisation.{OaaUrls, PayeJourneySpecBase}
import models.{CheckMode, GetItemsResponse, NormalMode, UserAnswers}
import org.mockito.ArgumentMatchers.{any, eq as meq}
import org.mockito.Mockito.{never, verify}
import play.api.libs.json.{JsString, Json}
import play.api.test.Helpers.*
import uk.gov.hmrc.http.{GatewayTimeoutException, UpstreamErrorResponse}

import scala.concurrent.Future

class RequestAuthorisationPayeEmpRefControllerSpec extends PayeJourneySpecBase {

  private def url(mode: models.Mode) = payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(mode).url
  private val pageUrl = url(NormalMode)

  "RequestAuthorisationPayeEmpRef Controller" - {

    behave like payeQuestionPage(
      pageUrl  = url,
      field    = "employerRef",
      before   = Json.obj(),
      valid    = ("123 / AB 12345", JsString("AB12345"), payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(NormalMode).url),
      invalid  = Seq(
        None                -> "Enter the employer PAYE reference",
        Some("   ")         -> "Enter the employer PAYE reference",
        Some("12/AB12345")   -> "Enter the employer PAYE reference in the correct format",
        Some("1234/AB1234") -> "Enter the employer PAYE reference in the correct format",
        Some("123AB12345")  -> "Enter the employer PAYE reference in the correct format"
      ),
      heading  = "What is the employer PAYE reference?",
      previous = requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad().url,
      stored   = Some(detailsUpTo("taxOffNo", "employerRef") -> "123/AB12345")
    )

    "must show the hint" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, None)

      running(app) {
        contentAsString(get(app, pageUrl)) must include("This is a 3 digit tax office number, a forward slash and a tax office reference, for example 123/AB45678")
      }
    }

    "must save the parts either side of the first /, without spaces and keeping case" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, None)

      running(app) {
        status(post(app, pageUrl, Some(" 123 / ab/12 34 "))) mustEqual SEE_OTHER
        savedClientDetails(sessionRepository) mustEqual Json.obj("taxOffNo" -> "123", "employerRef" -> "ab/1234")
      }
    }

    "the 30-request limit" - {

      "must ask for the agent's unsubmitted requests using the agent code from auth" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, None)

        running(app) {
          status(get(app, pageUrl)) mustEqual OK
          verify(connector).getItems(meq(payeAgent.agentCode), meq(1), meq(0), meq(30))(any())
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
          status(post(app, pageUrl, Some("123/AB12345"))) mustEqual SEE_OTHER
          verify(connector, never()).getItems(any(), any(), any(), any())(any())
        }
      }
    }

    "starting the journey" - {

      "must create the session, with request.service PAYE, when there is no saved data" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, None)

        running(app) {
          status(post(app, pageUrl, Some("123/AB12345"))) mustEqual SEE_OTHER

          val saved = savedAnswers(sessionRepository)
          saved.id mustEqual "id"
          saved.data mustEqual Json.obj("request" -> Json.obj("service" -> "PAYE", "clientDetails" -> Json.obj("taxOffNo" -> "123", "employerRef" -> "AB12345")))
        }
      }

      "must not pre-fill, and must drop the other service's details, when request.service is another service" in {

        val other = UserAnswers("id", Json.obj(
          "request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1111111111")),
          "other"   -> Json.obj("keep" -> true)
        ))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(other))

        running(app) {
          contentAsString(get(app, pageUrl)) must not include "1111111111"

          status(post(app, pageUrl, Some("123/AB12345"))) mustEqual SEE_OTHER
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "request" -> Json.obj("service" -> "PAYE", "clientDetails" -> Json.obj("taxOffNo" -> "123", "employerRef" -> "AB12345")),
            "other"   -> Json.obj("keep" -> true)
          )
        }
      }

      "must keep the later answers when the employer PAYE reference is changed" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

        running(app) {
          status(post(app, url(CheckMode), Some("456/XY99"))) mustEqual SEE_OTHER
          savedClientDetails(sessionRepository) mustEqual testClient ++ Json.obj("taxOffNo" -> "456", "employerRef" -> "XY99")
        }
      }
    }
  }
}
