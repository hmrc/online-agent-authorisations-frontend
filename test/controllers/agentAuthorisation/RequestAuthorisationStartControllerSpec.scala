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

import controllers.requestAuthorisation.routes as requestRoutes
import base.SpecBase
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.{FakeDataRetrievalAction, FakeIdentifierAction, IdentifierAction}
import models.requests.{AgentDetails, IdentifierRequest}
import models.{AgentEnrolment, GetItemsResponse, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, anyInt, eq as meq}
import org.mockito.Mockito.{never, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.mvc.*
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import controllers.actions.DataRetrievalAction
import controllers.routes as rootRoutes
import uk.gov.hmrc.http.{GatewayTimeoutException, UpstreamErrorResponse}
import views.html.agentAuthorisation.RequestAuthorisationStartView

import scala.concurrent.{ExecutionContext, Future}

class RequestAuthorisationStartControllerSpec extends SpecBase with MockitoSugar {

  private lazy val pageRoute: String = requestRoutes.RequestAuthorisationStartController.onPageLoad().url

  private val ignoreBody: BodyParser[AnyContent] = BodyParsers.utils.ignore[AnyContent](AnyContentAsEmpty)

  private class AgentIdentifierAction(agent: AgentDetails) extends IdentifierAction {
    override def invokeBlock[A](request: Request[A], block: IdentifierRequest[A] => Future[Result]): Future[Result] =
      block(IdentifierRequest(request, "id", agent))
    override def parser: BodyParser[AnyContent]               = ignoreBody
    override protected def executionContext: ExecutionContext = ExecutionContext.global
  }

  private def agentWith(enrolments: AgentEnrolment*): AgentDetails =
    FakeIdentifierAction.agent.copy(activatedEnrolments = enrolments)

  private def page(totalItems: Int): GetItemsResponse = GetItemsResponse(totalItems, Nil)

  private def mocks(itemsResult: Future[GetItemsResponse] = Future.successful(page(2))): (OnlineAgentAuthorisationsConnector, SessionRepository) = {
    val connector         = mock[OnlineAgentAuthorisationsConnector]
    val sessionRepository = mock[SessionRepository]

    when(connector.getItems(any(), anyInt(), anyInt(), anyInt())(any())).thenReturn(itemsResult)
    when(sessionRepository.set(any())).thenReturn(Future.successful(true))

    (connector, sessionRepository)
  }

  private def application(
                           connector: OnlineAgentAuthorisationsConnector,
                           sessionRepository: SessionRepository,
                           agent: AgentDetails = FakeIdentifierAction.agent,
                           userAnswers: Option[UserAnswers] = None
                         ): Application =
    new GuiceApplicationBuilder()
      .overrides(
        bind[IdentifierAction].toInstance(new AgentIdentifierAction(agent)),
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers)),
        bind[OnlineAgentAuthorisationsConnector].toInstance(connector),
        bind[SessionRepository].toInstance(sessionRepository)
      )
      .build()

  private def get(app: Application)  = route(app, FakeRequest(GET, pageRoute)).value
  private def post(app: Application) = route(app, FakeRequest(POST, pageRoute)).value

  private def savedAnswers(sessionRepository: SessionRepository): UserAnswers = {
    val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
    verify(sessionRepository).set(captor.capture())
    captor.getValue
  }

  "RequestAuthorisationStart Controller" - {

    "on page load" - {

      "must return OK and the steps view for an agent with more than one service" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, agentWith(AgentEnrolment.SaAgent, AgentEnrolment.CtAgent))

        running(app) {
          val request = FakeRequest(GET, pageRoute)
          val result  = route(app, request).value
          val view    = app.injector.instanceOf[RequestAuthorisationStartView]

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(singleService = false)(request, messages(app)).toString
        }
      }

      "must show all 5 steps, including the 7 working days and 30 days" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, agentWith(AgentEnrolment.PayeAgent))

        running(app) {
          val content = contentAsString(get(app))

          content must include("Choose the tax service. You must be registered for it.")
          content must include("Enter your client’s details.")
          content must include("Submit the request.")
          content must include("within 7 working days")
          content must include("about 30 days")
          content must include("enter it before it expires")
          content must not include """id="single-service""""
        }
      }

      "must show the single-service text, without the choose a service step, for an agent with one service" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, agentWith(AgentEnrolment.SaAgent))

        running(app) {
          val content = contentAsString(get(app))

          content must include("""id="single-service"""")
          content must not include "Choose the tax service"
          content must include("Enter your client’s details.")
        }
      }

      "must ask for the agent's unsubmitted requests using the agent code from auth" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          status(get(app)) mustEqual OK

          verify(connector).getItems(meq(FakeIdentifierAction.agent.agentCode), meq(1), meq(0), meq(30))(any())
        }
      }

      "must load the page with 29 unsubmitted requests" in {

        val (connector, sessionRepository) = mocks(Future.successful(page(29)))
        val app = application(connector, sessionRepository)

        running(app) {
          status(get(app)) mustEqual OK
        }
      }

      Seq(30, 31).foreach { total =>
        s"must redirect to Unsubmitted requests (AC6) with $total unsubmitted requests" in {

          val (connector, sessionRepository) = mocks(Future.successful(page(total)))
          val app = application(connector, sessionRepository, userAnswers = Some(emptyUserAnswers))

          running(app) {
            val result = get(app)

            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual OaaUrls.unsubmittedRequests
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      "must fail, and so show the error page, when the backend returns a 5xx" in {

        val (connector, sessionRepository) = mocks(Future.failed(UpstreamErrorResponse("boom", SERVICE_UNAVAILABLE)))
        val app = application(connector, sessionRepository)

        running(app) {
          get(app).failed.futureValue mustBe an[UpstreamErrorResponse]
        }
      }

      "must fail, and so show the error page, when the backend times out" in {

        val (connector, sessionRepository) = mocks(Future.failed(new GatewayTimeoutException("timed out")))
        val app = application(connector, sessionRepository)

        running(app) {
          get(app).failed.futureValue mustBe a[GatewayTimeoutException]
        }
      }

      "must remove the request section from the session and keep any other data" in {

        val existing = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA"), "other" -> Json.obj("keep" -> true)))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(existing))

        running(app) {
          status(get(app)) mustEqual OK

          savedAnswers(sessionRepository).data mustEqual Json.obj("other" -> Json.obj("keep" -> true))
        }
      }

      "must not write to the session when there is no saved data" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = None)

        running(app) {
          status(get(app)) mustEqual OK

          verify(sessionRepository, never()).set(any())
        }
      }

      "must have a Back link to the Authorisations page (AC1)" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          contentAsString(get(app)) must include(
            s"""href="${rootRoutes.AuthorisationsController.onPageLoad().url}" class="govuk-back-link""""
          )
        }
      }

      "must highlight Request authorisation in the service navigation" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          val content = contentAsString(get(app))

          """govuk-service-navigation__item--active">\s*<a aria-current="page" class="govuk-service-navigation__link" href="([^"]*)"""".r
            .findFirstMatchIn(content).map(_.group(1)) mustBe Some(pageRoute)
        }
      }

      "must post the Continue button back to this page" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          val content = contentAsString(get(app))

          content must include(s"""<form method="POST" novalidate action="${requestRoutes.RequestAuthorisationStartController.onSubmit().url}">""")
          content must include("""id="continue"""")
        }
      }
    }

    "on submit" - {

      Seq(
        Seq(AgentEnrolment.SaAgent),
        Seq(AgentEnrolment.CtAgent),
        Seq(AgentEnrolment.MgdAgent),
        Seq(AgentEnrolment.PayeAgent),
        Seq(AgentEnrolment.SaAgent, AgentEnrolment.CtAgent),
        AgentEnrolment.values.toSeq
      ).foreach { enrolments =>
        s"must go to the next page (AC3) for ${enrolments.map(_.key).mkString(", ")}" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, agentWith(enrolments*), userAnswers = Some(emptyUserAnswers))

          running(app) {
            val result = post(app)

            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad().url
          }
        }
      }

      "must not call the backend or write to the session" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(emptyUserAnswers))

        running(app) {
          status(post(app)) mustEqual SEE_OTHER

          verify(connector, never()).getItems(any(), anyInt(), anyInt(), anyInt())(any())
          verify(sessionRepository, never()).set(any())
        }
      }
    }
  }
}
