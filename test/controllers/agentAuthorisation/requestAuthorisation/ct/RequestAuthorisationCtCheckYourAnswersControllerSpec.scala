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
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.FakeIdentifierAction
import controllers.agentAuthorisation.{OaaUrls, CtJourneySpecBase}
import models.{AddItemRequest, AddItemResponse, AgentEnrolment, CheckMode, NormalMode, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, when}
import play.api.libs.json.{JsBoolean, JsObject, JsString, Json}
import play.api.test.Helpers.*
import repositories.SessionRepository
import uk.gov.hmrc.http.{GatewayTimeoutException, UpstreamErrorResponse}

import scala.concurrent.Future

class RequestAuthorisationCtCheckYourAnswersControllerSpec extends CtJourneySpecBase {

  private val pageUrl = ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad().url
  private val firstPage = ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(NormalMode).url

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

  "RequestAuthorisationCtCheckYourAnswers Controller" - {

    "on page load" - {

      "must show a row for each answer, with the headings, caption and Add request button" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

        running(app) {
          val result  = get(app, pageUrl)
          val content = contentAsString(result)

          status(result) mustEqual OK
          content must include("Check your answers before adding the request")
          content must include("""<span class="govuk-caption-l">Corporation Tax</span>""")
          content must include("Add the request")
          content must include("The request will be added to your unsubmitted requests. You can then submit it to HMRC with your other requests.")
          content must include("""id="add-request"""")
          content must include(s"""action="${ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onSubmit().url}"""")
          content must include("govuk-service-navigation__item--active")

          rows(content) mustBe Seq(
            "CT reference"               -> "9754100183",
            "Company details given"      -> "Registered office postcode",
            "Registered office postcode" -> "TF3 4ER",
            "Add your own reference"     -> "Yes",
            "Your reference"             -> "Joe CT"
          )
        }
      }

      "must give each row a Change link to its page in Check mode" in {

        val common = Seq(
          ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(CheckMode).url,
          ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(CheckMode).url,
          ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(CheckMode).url,
          ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(CheckMode).url
        )

        Seq(
          testClient        -> ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(CheckMode).url,
          testClientWithCrn -> ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(CheckMode).url
        ).foreach { case (details, branchUrl) =>

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, Some(ctAnswers(details)))

          running(app) {
            val content = contentAsString(get(app, pageUrl)).replace("&amp;", "&")

            (common :+ branchUrl).foreach { url =>
              url must endWith("?mode=change")
              content must include(s"""href="$url"""")
            }
          }
        }
      }

      "must show the Company Registration Number, and no postcode, when that is what the agent gave" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(testClientWithCrn)))

        running(app) {
          rows(contentAsString(get(app, pageUrl))) mustBe Seq(
            "CT reference"                -> "9754100183",
            "Company details given"       -> "Company Registration Number",
            "Company Registration Number" -> "54100183",
            "Add your own reference"      -> "Yes",
            "Your reference"              -> "Joe CT"
          )
        }
      }

      "must leave out the number, postcode and reference rows when registered abroad with no reference" in {

        val answers = ctAnswers(Json.obj("ctr" -> "9754100183", "ctKnownFact" -> "abroad", "refNeeded" -> false))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(answers))

        running(app) {
          val content = contentAsString(get(app, pageUrl))

          rows(content) mustBe Seq(
            "CT reference"           -> "9754100183",
            "Company details given"  -> "The company is registered abroad",
            "Add your own reference" -> "No"
          )
          backLink(content) mustBe Some(ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(NormalMode).url)
        }
      }

      "must go back to Your reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

        running(app) {
          backLink(contentAsString(get(app, pageUrl))) mustBe Some(ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(NormalMode).url)
        }
      }

      Seq(
        "there is no saved data"             -> None,
        "an answer is missing"               -> Some(ctAnswers(testClient - "ctKnownFact")),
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

      "must return 403 when the agent has no CT agent reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)), agentWith(AgentEnrolment.SaAgent))

        running(app) {
          status(get(app, pageUrl)) mustEqual FORBIDDEN
        }
      }
    }

    "on submit" - {

      "must send add-item exactly as the ticket for the test client" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER

          Json.toJson(sentRequest(connector)) mustEqual Json.parse(
            s"""{ "irAgentRef": "CT0001", "service": "CT", "agentOwnRef": "Joe CT", "status": 1, "gwAgentId": "${FakeIdentifierAction.agent.agentCode}",
               |  "knownFacts": "UTR^9754100183|POSTCODE^TF3 4ER|AS^N|ORGUNIT^0|", "clientName": "", "authCode": "", "expiryDate": null,
               |  "tryCount": 0, "batchId": null, "batchDate": null, "emailAddress": "agent@example.com", "channel": null, "userId": "cred-id" }""".stripMargin
          )
        }
      }

      Seq(
        ("the Company Registration Number", testClientWithCrn, "UTR^9754100183|CRN^54100183|AS^N|ORGUNIT^0|"),
        ("registered abroad", testClientAbroad, "UTR^9754100183|AS^Y|ORGUNIT^0|")
      ).foreach { case (description, details, expected) =>
        s"must send the known facts for $description" in {

          val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
          val app = application(connector, sessionRepository, Some(ctAnswers(details)))

          running(app) {
            status(post(app, pageUrl, None)) mustEqual SEE_OTHER
            sentRequest(connector).knownFacts mustEqual expected
          }
        }
      }

      "must send agentOwnRef null with no reference" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient - "clientRef" + ("refNeeded" -> JsBoolean(false)))))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          (Json.toJson(sentRequest(connector)) \ "agentOwnRef").get mustEqual play.api.libs.json.JsNull
        }
      }

      "must drop a leading 0 from the CT reference in the known facts, as legacy" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient + ("ctr" -> JsString("0123456789")))))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          sentRequest(connector).knownFacts must startWith("UTR^123456789|")
        }
      }

      "must send emailAddress null when auth has no email" in {

        val noEmail = ctAgent.copy(email = None)

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)), noEmail)

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          (Json.toJson(sentRequest(connector)) \ "emailAddress").get mustEqual play.api.libs.json.JsNull
        }
      }

      "must clear the request in Mongo, keeping other data, save what was added, and go to Request added" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient, "other" -> Json.obj("keep" -> true))))

        running(app) {
          val result = post(app, pageUrl, None)

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.requestAuthorisation.routes.RequestAddedController.onPageLoad().url
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "other"        -> Json.obj("keep" -> true),
            "requestAdded" -> Json.obj(
              "service"     -> "CT",
              "identifiers" -> Json.arr(Json.obj("labelKey" -> "requestAuthorisationCtReference.checkYourAnswersLabel", "value" -> "9754100183")),
              "clientRef"   -> "Joe CT"
            )
          )
        }
      }

      "must show the Company Registration Number on Request added, and no reference, when the agent gave a number but no reference" in {

        val answers = ctAnswers(testClientWithCrn - "clientRef" + ("refNeeded" -> JsBoolean(false)))

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(answers))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          savedAnswers(sessionRepository).get(pages.requestAuthorisation.RequestAddedPage).value mustEqual models.requestAuthorisation.RequestAdded(
            models.AgentService.CT,
            Seq(
              models.requestAuthorisation.ClientIdentifier("requestAuthorisationCtReference.checkYourAnswersLabel", "9754100183"),
              models.requestAuthorisation.ClientIdentifier("requestAuthorisationCtCRN.checkYourAnswersLabel", "54100183")
            ),
            None
          )
        }
      }

      "must set request.duplicate, keep the answers, and go to AC5 when the request already exists" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(-1)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

        running(app) {
          val result = post(app, pageUrl, None)

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual OaaUrls.alreadyRequested
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "request" -> Json.obj("service" -> "CT", "clientDetails" -> testClient, "duplicate" -> true)
          )
        }
      }

      Seq(
        "returns a 5xx" -> UpstreamErrorResponse("boom", INTERNAL_SERVER_ERROR),
        "times out"     -> new GatewayTimeoutException("timed out")
      ).foreach { case (description, error) =>
        s"must fail, and so show the error page, keeping the answers, when add-item $description" in {

          val (connector, sessionRepository) = withAddItem(Future.failed(error))
          val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

          running(app) {
            post(app, pageUrl, None).failed.futureValue mustBe error
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      Seq(
        ("the CT reference is missing", testClient - "ctr", ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(NormalMode).url),
        ("the CT reference is now invalid", testClient + ("ctr" -> JsString("12345")), ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(CheckMode).url),
        ("Which of these? is missing", testClient - "ctKnownFact", ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(NormalMode).url),
        ("Which of these? is now invalid", testClient + ("ctKnownFact" -> JsString("nope")), ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(NormalMode).url),
        ("the Company Registration Number is missing", testClientWithCrn - "crn", ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(NormalMode).url),
        ("the Company Registration Number is now invalid", testClientWithCrn + ("crn" -> JsString("123456789")), ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(CheckMode).url),
        ("the postcode is missing", testClient - "postCode", ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(NormalMode).url),
        ("the postcode is now invalid", testClient + ("postCode" -> JsString("TF3 4ER!")), ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(CheckMode).url),
        ("Add your own reference? is missing", testClient - "refNeeded", ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(NormalMode).url),
        ("the reference is missing", testClient - "clientRef", ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(NormalMode).url),
        ("the reference is now invalid", testClient + ("clientRef" -> JsString("Joe@SA")), ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(CheckMode).url)
      ).foreach { case (description, details, expected) =>
        s"must go to the page, and not call add-item, when $description" in {

          val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
          val app = application(connector, sessionRepository, Some(ctAnswers(details)))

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

      "must return 403, and not call add-item, when the agent has no CT agent reference" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(ctAnswers(testClient)), agentWith(AgentEnrolment.SaAgent))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual FORBIDDEN
          verify(connector, never()).addItem(any())(any())
        }
      }
    }
  }
}
