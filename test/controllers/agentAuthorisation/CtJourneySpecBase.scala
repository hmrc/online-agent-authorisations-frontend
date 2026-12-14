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

import controllers.requestAuthorisation.ct.routes as ctRoutes
import base.SpecBase
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.{DataRetrievalAction, FakeDataRetrievalAction, FakeIdentifierAction, IdentifierAction}
import models.requests.{AgentDetails, IdentifierRequest}
import models.{AgentEnrolment, GetItemsResponse, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, anyInt}
import org.mockito.Mockito.{never, verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsObject, JsString, JsValue, Json}
import play.api.mvc.*
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository

import scala.concurrent.{ExecutionContext, Future}

/** Shared set-up and behaviours for the AC4 Corporation Tax journey specs. */
trait CtJourneySpecBase extends SpecBase with MockitoSugar {

  private class AgentIdentifierAction(agent: AgentDetails) extends IdentifierAction {
    override def invokeBlock[A](request: Request[A], block: IdentifierRequest[A] => Future[Result]): Future[Result] =
      block(IdentifierRequest(request, "id", agent))
    override def parser: BodyParser[AnyContent]               = stubControllerComponents().parsers.default
    override protected def executionContext: ExecutionContext = ExecutionContext.global
  }

  /** An agent with these enrolments activated, as the auth action builds it. */
  def agentWith(enrolments: AgentEnrolment*): AgentDetails =
    FakeIdentifierAction.agent.copy(
      agentReferences     = enrolments.flatMap(e => e.services.map(_ -> s"${e.services.head.code}0001")).toMap,
      activatedEnrolments = enrolments
    )

  /** CT only, so AC3 was skipped. */
  val ctAgent: AgentDetails = agentWith(AgentEnrolment.CtAgent)

  /** The test client from the ticket, who gave the registered office postcode. */
  val testClient: JsObject = Json.obj(
    "ctr"         -> "9754100183",
    "ctKnownFact" -> "postCode",
    "postCode"    -> "TF3 4ER",
    "refNeeded"   -> true,
    "clientRef"   -> "Joe CT"
  )

  /** The test client, but giving the Company Registration Number. */
  val testClientWithCrn: JsObject = testClient - "postCode" + ("ctKnownFact" -> JsString("crn")) + ("crn" -> JsString("54100183"))

  /** The test client, but registered abroad. */
  val testClientAbroad: JsObject = testClient - "postCode" + ("ctKnownFact" -> JsString("abroad"))

  /** Answers with request.service CT and these client details. */
  def ctAnswers(clientDetails: JsObject, other: (String, JsValue)*): UserAnswers =
    UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT", "clientDetails" -> clientDetails)) ++ JsObject(other))

  def detailsUpTo(fields: String*): JsObject =
    JsObject(testClient.fields.filter { case (k, _) => fields.contains(k) })

  def mocks(itemsResult: Future[GetItemsResponse] = Future.successful(GetItemsResponse(2, Nil))): (OnlineAgentAuthorisationsConnector, SessionRepository) = {
    val connector         = mock[OnlineAgentAuthorisationsConnector]
    val sessionRepository = mock[SessionRepository]

    when(connector.getItems(any(), anyInt(), anyInt(), anyInt())(any())).thenReturn(itemsResult)
    when(sessionRepository.set(any())).thenReturn(Future.successful(true))

    (connector, sessionRepository)
  }

  def application(
                   connector: OnlineAgentAuthorisationsConnector,
                   sessionRepository: SessionRepository,
                   userAnswers: Option[UserAnswers],
                   agent: AgentDetails = ctAgent
                 ): Application =
    new GuiceApplicationBuilder()
      .overrides(
        bind[IdentifierAction].toInstance(new AgentIdentifierAction(agent)),
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers)),
        bind[OnlineAgentAuthorisationsConnector].toInstance(connector),
        bind[SessionRepository].toInstance(sessionRepository)
      )
      .build()

  def get(app: Application, url: String): Future[Result] = route(app, FakeRequest(GET, url)).value

  def post(app: Application, url: String, value: Option[String]): Future[Result] =
    route(app, FakeRequest(POST, url).withFormUrlEncodedBody(value.map("value" -> _).toSeq*)).value

  def savedAnswers(sessionRepository: SessionRepository): UserAnswers = {
    val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
    verify(sessionRepository).set(captor.capture())
    captor.getValue
  }

  def savedClientDetails(sessionRepository: SessionRepository): JsObject =
    (savedAnswers(sessionRepository).data \ "request" \ "clientDetails").as[JsObject]

  def backLink(content: String): Option[String] =
    """href="([^"]*)" class="govuk-back-link"""".r.findFirstMatchIn(content).map(_.group(1))

  def fieldError(content: String): Option[String] =
    """class="govuk-error-message"[^>]*>\s*<span class="govuk-visually-hidden">Error:</span>\s*([^<]*?)\s*</p>""".r
      .findFirstMatchIn(content).map(_.group(1))

  def unescape(html: String): String =
    html.replace("&#x27;", "'").replace("&amp;", "&").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")

  /**
   * What every CT question page does.
   *
   * @param pageUrl       the page in Normal and Check mode
   * @param before        client details the page needs before it can open
   * @param valid         a valid posted value, what is saved and the next page (Normal mode)
   * @param invalid       posted values and the error each gives
   * @param heading       the question
   * @param previous      the Back link in Normal mode
   */
  def ctQuestionPage(
                      pageUrl: models.Mode => String,
                      field: String,
                      before: JsObject,
                      valid: (String, JsValue, String),
                      invalid: Seq[(Option[String], String)],
                      heading: String,
                      previous: String,
                      complete: JsObject = testClient
                    ): Unit = {

    val normalUrl = pageUrl(models.NormalMode)
    val checkUrl  = pageUrl(models.CheckMode)
    val cyaUrl    = ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad().url
    val (postedValue, savedValue, nextUrl) = valid

    "on page load" - {

      "must return OK with the caption, question, Back link and service navigation" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(before)))

        running(app) {
          val result  = get(app, normalUrl)
          val content = contentAsString(result)

          status(result) mustEqual OK
          content must include("""<span class="govuk-caption-l">Corporation Tax</span>""")
          unescape(content) must include(heading)
          backLink(content) mustBe Some(previous)
          content must include(s"""govuk-service-navigation__item--active""")
          content must include("""id="continue"""")
          verify(sessionRepository, never()).set(any())
        }
      }

      "must pre-fill the saved answer" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(before + (field -> savedValue))))

        running(app) {
          val content = contentAsString(get(app, normalUrl))

          savedValue match {
            case play.api.libs.json.JsBoolean(b) => s"""value="$b"[^>]*checked""".r.findFirstIn(content) mustBe defined
            case JsString(v) if content.contains("govuk-radios__input") => s"""value="$v"[^>]*checked""".r.findFirstIn(content) mustBe defined
            case other                           => content must include(s"""value="${other.as[String]}"""")
          }
        }
      }

      "must go back to Check your answers in Check mode" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(before)))

        running(app) {
          backLink(contentAsString(get(app, checkUrl))) mustBe Some(cyaUrl)
        }
      }

      "must return 403 with the activate page, and make no backend call, when the agent has no CT agent reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(before)), agentWith(AgentEnrolment.SaAgent))

        running(app) {
          val result = get(app, normalUrl)

          status(result) mustEqual FORBIDDEN
          contentAsString(result) must include("You need to activate Corporation Tax for agents first")
          verifyNoInteractions(connector)
        }
      }
    }

    "on submit" - {

      invalid.foreach { case (value, message) =>
        s"must return 400 with '$message' in the summary and on the field, keep the value and save nothing for ${value.fold("nothing")(v => s"'$v'")}" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, Some(ctAnswers(before)))

          running(app) {
            val result  = post(app, normalUrl, value)
            val content = unescape(contentAsString(result))

            status(result) mustEqual BAD_REQUEST
            content must include("govuk-error-summary")
            content must include(s""">$message</a>""")
            fieldError(content) mustBe Some(message)
            content must include("<title>Error:")
            // A text input shows what was typed; radios only have their own values
            value.filter(_.nonEmpty).filterNot(_ => content.contains("govuk-radios__input")).foreach(v => content must include(s"""value="$v""""))
            Seq("valid", "Please check", "ERROR:").foreach(word => message must not include word)
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      s"must save the answer to request.clientDetails.$field and go to the next page" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(before)))

        running(app) {
          val result = post(app, normalUrl, Some(postedValue))

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual nextUrl
          (savedClientDetails(sessionRepository) \ field).get mustEqual savedValue
        }
      }

      "must go back to Check your answers in Check mode when the journey is complete" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(complete)))

        running(app) {
          val result = post(app, checkUrl, Some(postedValue))

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual cyaUrl
        }
      }

      "must return 403, and save nothing, when the agent has no CT agent reference" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(before)), agentWith(AgentEnrolment.SaAgent))

        running(app) {
          status(post(app, normalUrl, Some(postedValue))) mustEqual FORBIDDEN
          verify(sessionRepository, never()).set(any())
        }
      }
    }
  }

  /** A later page: opens only with the earlier answers and request.service CT. */
  def laterPage(pageUrl: String, before: JsObject, postedValue: String): Unit = {

    val firstPage = ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(models.NormalMode).url

    "must redirect to page 1" - {

      "when there is no saved data" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, None)

        running(app) {
          redirectLocation(get(app, pageUrl)).value mustEqual firstPage
          redirectLocation(post(app, pageUrl, Some(postedValue))).value mustEqual firstPage
          verify(sessionRepository, never()).set(any())
        }
      }

      "when request.service is another service" in {

        val other = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> before)))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(other))

        running(app) {
          redirectLocation(get(app, pageUrl)).value mustEqual firstPage
        }
      }

      before.keys.toSeq.sorted.foreach { missing =>
        s"when the earlier answer $missing is missing" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, Some(ctAnswers(before - missing)))

          running(app) {
            redirectLocation(get(app, pageUrl)).value mustEqual firstPage
          }
        }
      }
    }
  }
}
