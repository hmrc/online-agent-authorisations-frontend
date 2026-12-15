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
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.FakeIdentifierAction
import controllers.agentAuthorisation.{OaaUrls, PayeJourneySpecBase}
import models.{AddItemRequest, AddItemResponse, AgentEnrolment, CheckMode, NormalMode, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, when}
import play.api.libs.json.{JsBoolean, JsObject, JsString, Json}
import play.api.test.Helpers.*
import repositories.SessionRepository
import uk.gov.hmrc.http.{GatewayTimeoutException, UpstreamErrorResponse}

import scala.concurrent.Future

class RequestAuthorisationPayeCheckYourAnswersControllerSpec extends PayeJourneySpecBase {

  private val pageUrl = payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad().url
  private val firstPage = payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(NormalMode).url

  private def withAddItem(result: Future[AddItemResponse]): (OnlineAgentAuthorisationsConnector, SessionRepository) = {
    val (connector, sessionRepository) = mocks()
    when(connector.addItem(any())(any())).thenReturn(result)
    (connector, sessionRepository)
  }

  private def sentRequest(connector: OnlineAgentAuthorisationsConnector): AddItemRequest = {
    val captor = ArgumentCaptor.forClass(classOf[AddItemRequest])
    verify(connector).addItem(captor.capture())(any())
    captor.getValue
  }

  /** The summary list rows as (key, value). */
  private def rows(content: String): Seq[(String, String)] =
    """(?s)<dt class="govuk-summary-list__key">\s*(.*?)\s*</dt>\s*<dd class="govuk-summary-list__value">\s*(.*?)\s*</dd>""".r
      .findAllMatchIn(content).map(m => m.group(1) -> m.group(2)).toSeq

  "RequestAuthorisationPayeCheckYourAnswers Controller" - {

    "on page load" - {

      "must show a row for each answer, with the headings, caption and Add request button" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

        running(app) {
          val result  = get(app, pageUrl)
          val content = contentAsString(result)

          status(result) mustEqual OK
          content must include("Check your answers before adding the request")
          content must include("""<span class="govuk-caption-l">PAYE for employers</span>""")
          content must include("Add the request")
          content must include("The request will be added to your unsubmitted requests. You can then submit it to HMRC with your other requests.")
          content must include("""id="add-request"""")
          content must include(s"""action="${payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onSubmit().url}"""")
          content must include("govuk-service-navigation__item--active")

          rows(content) mustBe Seq(
            "Employer PAYE reference"   -> "123/AB12345",
            "Accounts Office reference" -> "123PA00123456",
            "Add your own reference"    -> "Yes",
            "Your reference"            -> "Joe PAYE"
          )
        }
      }

      "must give each row a Change link to its page in Check mode" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

        running(app) {
          val content = contentAsString(get(app, pageUrl)).replace("&amp;", "&")

          Seq(
            payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(CheckMode).url,
            payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(CheckMode).url,
            payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(CheckMode).url,
            payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(CheckMode).url
          ).foreach { url =>
            url must endWith("?mode=change")
            content must include(s"""href="$url"""")
          }
        }
      }

      "must leave out the reference row when there is no reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient - "clientRef" + ("refNeeded" -> JsBoolean(false)))))

        running(app) {
          val content = contentAsString(get(app, pageUrl))

          rows(content) mustBe Seq(
            "Employer PAYE reference"   -> "123/AB12345",
            "Accounts Office reference" -> "123PA00123456",
            "Add your own reference"    -> "No"
          )
          backLink(content) mustBe Some(payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(NormalMode).url)
        }
      }

      "must go back to Your reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

        running(app) {
          backLink(contentAsString(get(app, pageUrl))) mustBe Some(payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(NormalMode).url)
        }
      }

      Seq(
        "there is no saved data"             -> None,
        "an answer is missing"               -> Some(payeAnswers(testClient - "acctOffRef")),
        "request.service is another service" -> Some(UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> testClient))))
      ).foreach { case (description, answers) =>
        s"must redirect to page 1 when $description" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, answers)

          running(app) {
            redirectLocation(get(app, pageUrl)).value mustEqual firstPage
          }
        }
      }

      "must return 403 when the agent has no PAYE agent reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)), agentWith(AgentEnrolment.SaAgent))

        running(app) {
          status(get(app, pageUrl)) mustEqual FORBIDDEN
        }
      }
    }

    "on submit" - {

      "must send add-item exactly as the ticket for the test client" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER

          Json.toJson(sentRequest(connector)) mustEqual Json.parse(
            s"""{ "irAgentRef": "PAYE0001", "service": "PAYE", "agentOwnRef": "Joe PAYE", "status": 1, "gwAgentId": "${FakeIdentifierAction.agent.agentCode}",
               |  "knownFacts": "TAXOFFICE^123|EMPREF^AB12345|AOREF^123PA00123456|", "clientName": "", "authCode": "", "expiryDate": null,
               |  "tryCount": 0, "batchId": null, "batchDate": null, "emailAddress": "agent@example.com", "channel": null, "userId": "cred-id" }""".stripMargin
          )
        }
      }

      "must send agentOwnRef null with no reference" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient - "clientRef" + ("refNeeded" -> JsBoolean(false)))))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          (Json.toJson(sentRequest(connector)) \ "agentOwnRef").get mustEqual play.api.libs.json.JsNull
        }
      }

      "must send emailAddress null when auth has no email" in {

        val noEmail = payeAgent.copy(email = None)

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)), noEmail)

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          (Json.toJson(sentRequest(connector)) \ "emailAddress").get mustEqual play.api.libs.json.JsNull
        }
      }

      "must clear the request in Mongo, keeping other data, save what was added, and go to Request added" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient, "other" -> Json.obj("keep" -> true))))

        running(app) {
          val result = post(app, pageUrl, None)

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.requestAuthorisation.routes.RequestAddedController.onPageLoad().url
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "other"        -> Json.obj("keep" -> true),
            "requestAdded" -> Json.obj(
              "service"     -> "PAYE",
              "identifiers" -> Json.arr(
                Json.obj("labelKey" -> "requestAuthorisationPayeEmpRef.checkYourAnswersLabel", "value" -> "123/AB12345"),
                Json.obj("labelKey" -> "requestAuthorisationPayeAORef.checkYourAnswersLabel", "value" -> "123PA00123456")
              ),
              "clientRef"   -> "Joe PAYE"
            )
          )
        }
      }

      "must set request.duplicate, keep the answers, and go to AC5 when the request already exists" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(-1)))
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

        running(app) {
          val result = post(app, pageUrl, None)

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual OaaUrls.alreadyRequested
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "request" -> Json.obj("service" -> "PAYE", "clientDetails" -> testClient, "duplicate" -> true)
          )
        }
      }

      Seq(
        "returns a 5xx" -> UpstreamErrorResponse("boom", INTERNAL_SERVER_ERROR),
        "times out"     -> new GatewayTimeoutException("timed out")
      ).foreach { case (description, error) =>
        s"must fail, and so show the error page, keeping the answers, when add-item $description" in {

          val (connector, sessionRepository) = withAddItem(Future.failed(error))
          val app = application(connector, sessionRepository, Some(payeAnswers(testClient)))

          running(app) {
            post(app, pageUrl, None).failed.futureValue mustBe error
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      Seq(
        ("the tax office number is missing", testClient - "taxOffNo", payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(NormalMode).url),
        ("the tax office reference is missing", testClient - "employerRef", payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(NormalMode).url),
        ("the employer PAYE reference is now invalid", testClient + ("taxOffNo" -> JsString("12")), payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(CheckMode).url),
        ("the Accounts Office reference is missing", testClient - "acctOffRef", payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(NormalMode).url),
        ("the Accounts Office reference is now invalid", testClient + ("acctOffRef" -> JsString("12PA00123456")), payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(CheckMode).url),
        ("Add your own reference? is missing", testClient - "refNeeded", payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(NormalMode).url),
        ("the reference is missing", testClient - "clientRef", payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(NormalMode).url),
        ("the reference is now invalid", testClient + ("clientRef" -> JsString("Joe@SA")), payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(CheckMode).url)
      ).foreach { case (description, details, expected) =>
        s"must go to the page, and not call add-item, when $description" in {

          val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
          val app = application(connector, sessionRepository, Some(payeAnswers(details)))

          running(app) {
            redirectLocation(post(app, pageUrl, None)).value mustEqual expected
            verify(connector, never()).addItem(any())(any())
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      "must go to page 1, and not call add-item, when request.service is another service" in {

        val other = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> testClient)))

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(other))

        running(app) {
          redirectLocation(post(app, pageUrl, None)).value mustEqual firstPage
          verify(connector, never()).addItem(any())(any())
        }
      }

      "must return 403, and not call add-item, when the agent has no PAYE agent reference" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(payeAnswers(testClient)), agentWith(AgentEnrolment.SaAgent))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual FORBIDDEN
          verify(connector, never()).addItem(any())(any())
        }
      }
    }
  }
}
