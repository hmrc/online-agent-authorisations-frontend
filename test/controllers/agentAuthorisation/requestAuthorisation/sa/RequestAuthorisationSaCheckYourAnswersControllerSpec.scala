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
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.FakeIdentifierAction
import controllers.agentAuthorisation.{OaaUrls, SaJourneySpecBase}
import models.{AddItemRequest, AddItemResponse, AgentEnrolment, CheckMode, NormalMode, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, when}
import play.api.libs.json.{JsBoolean, JsObject, JsString, Json}
import play.api.test.Helpers.*
import repositories.SessionRepository
import uk.gov.hmrc.http.{GatewayTimeoutException, UpstreamErrorResponse}

import scala.concurrent.Future

class RequestAuthorisationSaCheckYourAnswersControllerSpec extends SaJourneySpecBase {

  private val pageUrl = saRoutes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad().url
  private val firstPage = saRoutes.RequestAuthorisationSaUTRController.onPageLoad(NormalMode).url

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

  "RequestAuthorisationSaCheckYourAnswers Controller" - {

    "on page load" - {

      "must show a row for each answer, with the headings, caption and Add request button" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

        running(app) {
          val result  = get(app, pageUrl)
          val content = contentAsString(result)

          status(result) mustEqual OK
          content must include("Check your answers before adding the request")
          content must include("""<span class="govuk-caption-l">Self Assessment</span>""")
          content must include("Add the request")
          content must include("The request will be added to your unsubmitted requests. You can then submit it to HMRC with your other requests.")
          content must include("""id="add-request"""")
          content must include(s"""action="${saRoutes.RequestAuthorisationSaCheckYourAnswersController.onSubmit().url}"""")
          content must include("govuk-service-navigation__item--active")

          rows(content) mustBe Seq(
            "Unique Taxpayer Reference (UTR)"      -> "1897676568",
            "Know their National Insurance number" -> "No",
            "Lives abroad"                    -> "No",
            "Postcode"                        -> "TF3 4ER",
            "Add your own reference"          -> "Yes",
            "Your reference"                  -> "Joe SA"
          )
        }
      }

      "must give each row a Change link to its page in Check mode" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(saAnswers(testClientWithNino)))

        running(app) {
          val content = contentAsString(get(app, pageUrl)).replace("&amp;", "&")

          Seq(
            saRoutes.RequestAuthorisationSaUTRController.onPageLoad(CheckMode).url,
            saRoutes.RequestAuthorisationSaNINeededController.onPageLoad(CheckMode).url,
            saRoutes.RequestAuthorisationSaNIController.onPageLoad(CheckMode).url,
            saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(CheckMode).url,
            saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(CheckMode).url,
            saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(CheckMode).url,
            saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(CheckMode).url
          ).foreach { url =>
            url must endWith("?mode=change")
            content must include(s"""href="$url"""")
          }
        }
      }

      "must leave out the postcode and reference rows when the client lives abroad and there is no reference" in {

        val answers = saAnswers(Json.obj("utr" -> "1897676568", "ninoNeeded" -> true, "nino" -> "QQ123456C", "abroad" -> true, "refNeeded" -> false))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(answers))

        running(app) {
          val content = contentAsString(get(app, pageUrl))

          rows(content) mustBe Seq(
            "Unique Taxpayer Reference (UTR)"      -> "1897676568",
            "Know their National Insurance number" -> "Yes",
            "National Insurance number"            -> "QQ123456C",
            "Lives abroad"                    -> "Yes",
            "Add your own reference"          -> "No"
          )
          backLink(content) mustBe Some(saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(NormalMode).url)
        }
      }

      "must go back to Your reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

        running(app) {
          backLink(contentAsString(get(app, pageUrl))) mustBe Some(saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(NormalMode).url)
        }
      }

      Seq(
        "there is no saved data"             -> None,
        "an answer is missing"               -> Some(saAnswers(testClient - "abroad")),
        "request.service is another service" -> Some(UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT", "clientDetails" -> testClient))))
      ).foreach { case (description, answers) =>
        s"must redirect to page 1 when $description" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, answers)

          running(app) {
            redirectLocation(get(app, pageUrl)).value mustEqual firstPage
          }
        }
      }

      "must return 403 when the agent has no SA agent reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)), agentWith(AgentEnrolment.CtAgent))

        running(app) {
          status(get(app, pageUrl)) mustEqual FORBIDDEN
        }
      }
    }

    "on submit" - {

      "must send add-item exactly as the ticket for the test client" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER

          Json.toJson(sentRequest(connector)) mustEqual Json.parse(
            s"""{ "irAgentRef": "SA0001", "service": "SA", "agentOwnRef": "Joe SA", "status": 1, "gwAgentId": "${FakeIdentifierAction.agent.agentCode}",
               |  "knownFacts": "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|", "clientName": "", "authCode": "", "expiryDate": null,
               |  "tryCount": 0, "batchId": null, "batchDate": null, "emailAddress": "agent@example.com", "channel": null, "userId": "cred-id" }""".stripMargin
          )
        }
      }

      "must send ABROADSIGNAL Y and a blank postcode when the client lives abroad, and agentOwnRef null with no reference" in {

        val answers = saAnswers(Json.obj("utr" -> "1897676568", "ninoNeeded" -> true, "nino" -> "QQ123456C", "abroad" -> true, "refNeeded" -> false))

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(answers))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER

          val sent = sentRequest(connector)
          sent.knownFacts mustEqual "UTR^1897676568|NINO^QQ123456C|POSTCODE^|ABROADSIGNAL^Y|"
          sent.agentOwnRef mustBe None
          (Json.toJson(sent) \ "agentOwnRef").get mustEqual play.api.libs.json.JsNull
        }
      }

      "must drop a leading 0 from the UTR in the known facts, as legacy" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(saAnswers(testClient + ("utr" -> JsString("0123456789")))))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          sentRequest(connector).knownFacts must startWith("UTR^123456789|")
        }
      }

      "must send emailAddress null when auth has no email" in {

        val noEmail = saAgent.copy(email = None)

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)), noEmail)

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          (Json.toJson(sentRequest(connector)) \ "emailAddress").get mustEqual play.api.libs.json.JsNull
        }
      }

      "must clear the request in Mongo, keeping other data, save what was added, and go to Request added" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(saAnswers(testClient, "other" -> Json.obj("keep" -> true))))

        running(app) {
          val result = post(app, pageUrl, None)

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.requestAuthorisation.routes.RequestAddedController.onPageLoad().url
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "other"        -> Json.obj("keep" -> true),
            "requestAdded" -> Json.obj(
              "service"     -> "SA",
              "identifiers" -> Json.arr(Json.obj("labelKey" -> "requestAuthorisationSaUTR.checkYourAnswersLabel", "value" -> "1897676568")),
              "clientRef"   -> "Joe SA"
            )
          )
        }
      }

      "must show the NI number on Request added, and no reference, when the agent gave a number but no reference" in {

        val answers = saAnswers(testClientWithNino - "clientRef" + ("refNeeded" -> JsBoolean(false)))

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(answers))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual SEE_OTHER
          savedAnswers(sessionRepository).get(pages.requestAuthorisation.RequestAddedPage).value mustEqual models.requestAuthorisation.RequestAdded(
            models.AgentService.SA,
            Seq(
              models.requestAuthorisation.ClientIdentifier("requestAuthorisationSaUTR.checkYourAnswersLabel", "1897676568"),
              models.requestAuthorisation.ClientIdentifier("requestAuthorisationSaNI.checkYourAnswersLabel", "QQ123456C")
            ),
            None
          )
        }
      }

      "must set request.duplicate, keep the answers, and go to AC5 when the request already exists" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(-1)))
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

        running(app) {
          val result = post(app, pageUrl, None)

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual OaaUrls.alreadyRequested
          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "request" -> Json.obj("service" -> "SA", "clientDetails" -> testClient, "duplicate" -> true)
          )
        }
      }

      Seq(
        "returns a 5xx" -> UpstreamErrorResponse("boom", INTERNAL_SERVER_ERROR),
        "times out"     -> new GatewayTimeoutException("timed out")
      ).foreach { case (description, error) =>
        s"must fail, and so show the error page, keeping the answers, when add-item $description" in {

          val (connector, sessionRepository) = withAddItem(Future.failed(error))
          val app = application(connector, sessionRepository, Some(saAnswers(testClient)))

          running(app) {
            post(app, pageUrl, None).failed.futureValue mustBe error
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      Seq(
        ("the UTR is missing", testClient - "utr", saRoutes.RequestAuthorisationSaUTRController.onPageLoad(NormalMode).url),
        ("the UTR is now invalid", testClient + ("utr" -> JsString("12345")), saRoutes.RequestAuthorisationSaUTRController.onPageLoad(CheckMode).url),
        ("the NI number is now invalid", testClient + ("ninoNeeded" -> JsBoolean(true)) + ("nino" -> JsString("QQ12")), saRoutes.RequestAuthorisationSaNIController.onPageLoad(CheckMode).url),
        ("Lives abroad? is missing", testClient - "abroad", saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode).url),
        ("the postcode is missing", testClient - "postCode", saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(NormalMode).url),
        ("the postcode is now invalid", testClient + ("postCode" -> JsString("TF3 4ER!")), saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(CheckMode).url),
        ("Add your own reference? is missing", testClient - "refNeeded", saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(NormalMode).url),
        ("the reference is missing", testClient - "clientRef", saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(NormalMode).url),
        ("the reference is now invalid", testClient + ("clientRef" -> JsString("Joe@SA")), saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(CheckMode).url)
      ).foreach { case (description, details, expected) =>
        s"must go to the page, and not call add-item, when $description" in {

          val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
          val app = application(connector, sessionRepository, Some(saAnswers(details)))

          running(app) {
            redirectLocation(post(app, pageUrl, None)).value mustEqual expected
            verify(connector, never()).addItem(any())(any())
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      "must go to page 1, and not call add-item, when request.service is another service" in {

        val other = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT", "clientDetails" -> testClient)))

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(other))

        running(app) {
          redirectLocation(post(app, pageUrl, None)).value mustEqual firstPage
          verify(connector, never()).addItem(any())(any())
        }
      }

      "must return 403, and not call add-item, when the agent has no SA agent reference" in {

        val (connector, sessionRepository) = withAddItem(Future.successful(AddItemResponse(42)))
        val app = application(connector, sessionRepository, Some(saAnswers(testClient)), agentWith(AgentEnrolment.CtAgent))

        running(app) {
          status(post(app, pageUrl, None)) mustEqual FORBIDDEN
          verify(connector, never()).addItem(any())(any())
        }
      }
    }
  }
}
