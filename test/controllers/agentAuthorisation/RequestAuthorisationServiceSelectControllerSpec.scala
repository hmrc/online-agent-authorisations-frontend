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

import controllers.requestAuthorisation.cis.routes as cisRoutes
import controllers.requestAuthorisation.ers.routes as ersRoutes
import controllers.requestAuthorisation.ct.routes as ctRoutes
import controllers.requestAuthorisation.paye.routes as payeRoutes
import controllers.requestAuthorisation.sa.routes as saRoutes
import controllers.requestAuthorisation.routes as requestRoutes
import base.SpecBase
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.{DataRetrievalAction, FakeDataRetrievalAction, FakeIdentifierAction, IdentifierAction}
import forms.RequestAuthorisationServiceSelectFormProvider
import models.requests.{AgentDetails, IdentifierRequest}
import models.{AgentEnrolment, AgentService, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.RequestServicePage
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.mvc.*
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.agentAuthorisation.RequestAuthorisationServiceSelectView

import scala.concurrent.{ExecutionContext, Future}

class RequestAuthorisationServiceSelectControllerSpec extends SpecBase with MockitoSugar {

  private lazy val pageRoute: String = requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad().url

  private val form = new RequestAuthorisationServiceSelectFormProvider()()

  private val errorMessage = "Select the service you want your client to authorise you for"

  private class AgentIdentifierAction(agent: AgentDetails) extends IdentifierAction {
    override def invokeBlock[A](request: Request[A], block: IdentifierRequest[A] => Future[Result]): Future[Result] =
      block(IdentifierRequest(request, "id", agent))
    override def parser: BodyParser[AnyContent]               = stubControllerComponents().parsers.default
    override protected def executionContext: ExecutionContext = ExecutionContext.global
  }

  /** An agent with these enrolments activated, as the auth action builds it. */
  private def agentWith(enrolments: AgentEnrolment*): AgentDetails =
    FakeIdentifierAction.agent.copy(
      agentReferences     = enrolments.flatMap(_.services).map(_ -> "REF").toMap,
      activatedEnrolments = enrolments
    )

  private val everyEnrolment: AgentDetails = agentWith(AgentEnrolment.values.toSeq*)

  private def mocks(): (OnlineAgentAuthorisationsConnector, SessionRepository) = {
    val connector         = mock[OnlineAgentAuthorisationsConnector]
    val sessionRepository = mock[SessionRepository]
    when(sessionRepository.set(any())).thenReturn(Future.successful(true))
    (connector, sessionRepository)
  }

  private def application(
                           connector: OnlineAgentAuthorisationsConnector,
                           sessionRepository: SessionRepository,
                           agent: AgentDetails = everyEnrolment,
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

  private def get(app: Application) = route(app, FakeRequest(GET, pageRoute)).value

  private def post(app: Application, value: Option[String]) =
    route(app, FakeRequest(POST, pageRoute).withFormUrlEncodedBody(value.map("value" -> _).toSeq*)).value

  private def savedAnswers(sessionRepository: SessionRepository): UserAnswers = {
    val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
    verify(sessionRepository).set(captor.capture())
    captor.getValue
  }

  /** The radio values on the page, in the order shown. */
  private def radioValues(content: String): Seq[String] =
    """class="govuk-radios__input"[^>]*value="([^"]*)"""".r.findAllMatchIn(content).map(_.group(1)).toSeq

  private val allCodes = Seq("PAYE", "CIS", "PAYERS", "CT", "SA", "EUVAT", "NOVA", "MOSS", "MOSSNU", "MGD")

  "RequestAuthorisationServiceSelect Controller" - {

    "on page load" - {

      "must return OK and the view for an agent with more than one service" in {

        val (connector, sessionRepository) = mocks()
        val agent = agentWith(AgentEnrolment.SaAgent, AgentEnrolment.CtAgent)
        val app   = application(connector, sessionRepository, agent)

        running(app) {
          val request = FakeRequest(GET, pageRoute)
          val result  = route(app, request).value
          val view    = app.injector.instanceOf[RequestAuthorisationServiceSelectView]

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(form, Seq(AgentService.CT, AgentService.SA))(request, messages(app)).toString
        }
      }

      Seq(
        (AgentEnrolment.SaAgent, "SA", "self-assessment"),
        (AgentEnrolment.CtAgent, "CT", "corporation-tax"),
        (AgentEnrolment.MgdAgent, "MGD", "machine-games-duty")
      ).foreach { case (enrolment, code, slug) =>
        s"must save $code and go straight to the $slug client details form for an agent with only ${enrolment.key}" in {

          val existing = UserAnswers("id", Json.obj("other" -> Json.obj("keep" -> true)))

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, agentWith(enrolment), Some(existing))

          running(app) {
            val result = get(app)

            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual (
              if (code == "SA") saRoutes.RequestAuthorisationSaUTRController.onPageLoad(models.NormalMode).url
              else if (code == "CT") ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(models.NormalMode).url
              else if (code == "PAYE") payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(models.NormalMode).url
              else if (code == "CIS") cisRoutes.RequestAuthorisationCisEmpRefController.onPageLoad(models.NormalMode).url
              else if (code == "PAYERS") ersRoutes.RequestAuthorisationErsEmpRefController.onPageLoad(models.NormalMode).url
              else s"${requestRoutes.RequestAuthorisationStartController.onPageLoad().url}/$slug/client-details"
            )
            savedAnswers(sessionRepository).data mustEqual Json.obj("other" -> Json.obj("keep" -> true), "request" -> Json.obj("service" -> code))
            verifyNoInteractions(connector)
          }
        }
      }

      "must create the session for a one-service agent with no saved data" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, agentWith(AgentEnrolment.SaAgent), None)

        running(app) {
          status(get(app)) mustEqual SEE_OTHER

          val saved = savedAnswers(sessionRepository)
          saved.id mustEqual "id"
          saved.data mustEqual Json.obj("request" -> Json.obj("service" -> "SA"))
        }
      }

      "must show all 10 services in the fixed order, and never plain UK VAT, for an agent with every enrolment" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          val content = contentAsString(get(app))

          radioValues(content) mustEqual allCodes
          content must not include "UKVAT"
        }
      }

      Seq(
        (Seq(AgentEnrolment.SaAgent, AgentEnrolment.PayeAgent), Seq("PAYE", "CIS", "PAYERS", "SA")),
        (Seq(AgentEnrolment.PayeAgent), Seq("PAYE", "CIS", "PAYERS")),
        (Seq(AgentEnrolment.HmceVatAgent), Seq("EUVAT", "NOVA", "MOSS", "MOSSNU")),
        (Seq(AgentEnrolment.NovrnAgent), Seq("EUVAT", "NOVA", "MOSS", "MOSSNU")),
        (Seq(AgentEnrolment.HmceVatAgent, AgentEnrolment.NovrnAgent), Seq("EUVAT", "NOVA", "MOSS", "MOSSNU")),
        (Seq(AgentEnrolment.MgdAgent, AgentEnrolment.CtAgent), Seq("CT", "MGD"))
      ).foreach { case (enrolments, expected) =>
        s"must show only ${expected.mkString(", ")} for ${enrolments.map(_.key).mkString(" and ")}" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, agentWith(enrolments*))

          running(app) {
            radioValues(contentAsString(get(app))) mustEqual expected
          }
        }
      }

      "must show each radio's label and hint" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          val content = contentAsString(get(app))
          val msgs    = messages(app)

          allCodes.foreach { code =>
            val label = msgs(s"requestAuthorisationServiceSelect.$code")
            val hint  = msgs(s"requestAuthorisationServiceSelect.$code.hint")

            label must not startWith "requestAuthorisationServiceSelect"
            hint must not startWith "requestAuthorisationServiceSelect"
            content must include(label)
            content must include(hint)
          }

          content must include("Which service do you want your client to authorise you for?")
          content must include("Includes trusts and partnerships. You’ll need their UTR, postcode, and National Insurance number if you have it.")
          content must include("Employment Related Securities (ERS)")
          content must include("VAT Mini One Stop Shop (non-Union scheme)")
        }
      }

      "must select nothing when there is no saved service" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(emptyUserAnswers))

        running(app) {
          contentAsString(get(app)) must not include "checked"
        }
      }

      "must pre-select the saved service when the agent comes back from AC4" in {

        val saved = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT")))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(saved))

        running(app) {
          val request = FakeRequest(GET, pageRoute)
          val result  = route(app, request).value
          val view    = app.injector.instanceOf[RequestAuthorisationServiceSelectView]

          contentAsString(result) mustEqual view(form.fill(AgentService.CT), everyEnrolment.requestableServices)(request, messages(app)).toString
          """value="CT"[^>]*checked""".r.findFirstIn(contentAsString(result)) mustBe defined
        }
      }

      "must not pre-select a saved service the agent does not hold" in {

        val saved = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT")))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, agentWith(AgentEnrolment.SaAgent, AgentEnrolment.PayeAgent), Some(saved))

        running(app) {
          contentAsString(get(app)) must not include "checked"
        }
      }

      "must not call the backend or write to the session" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(emptyUserAnswers))

        running(app) {
          status(get(app)) mustEqual OK

          verifyNoInteractions(connector)
          verify(sessionRepository, never()).set(any())
        }
      }

      "must have a Back link to Request authorisation (AC2)" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          contentAsString(get(app)) must include(
            s"""href="${requestRoutes.RequestAuthorisationStartController.onPageLoad().url}" class="govuk-back-link""""
          )
        }
      }

      "must highlight Request authorisation in the service navigation" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          """govuk-service-navigation__item--active">\s*<a aria-current="page" class="govuk-service-navigation__link" href="([^"]*)"""".r
            .findFirstMatchIn(contentAsString(get(app))).map(_.group(1)) mustBe Some(requestRoutes.RequestAuthorisationStartController.onPageLoad().url)
        }
      }

      "must post the Continue button back to this page" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          val content = contentAsString(get(app))

          content must include(s"""action="${requestRoutes.RequestAuthorisationServiceSelectController.onSubmit().url}"""")
          content must include("""id="continue"""")
        }
      }
    }

    "on submit" - {

      Seq(
        ("nothing is selected", None),
        ("the value is not a service code", Some("NOTASERVICE")),
        ("the value is plain UK VAT", Some("UKVAT"))
      ).foreach { case (description, value) =>
        s"must return 400 with the error in the summary and on the field when $description" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, userAnswers = Some(emptyUserAnswers))

          running(app) {
            val result  = post(app, value)
            val content = contentAsString(result)

            status(result) mustEqual BAD_REQUEST
            content must include("govuk-error-summary")
            content must include(s"""<a href="#value_0">$errorMessage</a>""")
            """class="govuk-error-message"[^>]*>\s*<span class="govuk-visually-hidden">Error:</span>\s*([^<]*?)\s*</p>""".r
              .findFirstMatchIn(content).map(_.group(1)) mustBe Some(errorMessage)
            radioValues(content) mustEqual allCodes
            verify(sessionRepository, never()).set(any())
          }
        }
      }

      "must return 403 with the service to activate, and leave the session alone, for a service the agent does not hold" in {

        val saved = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA")))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, agentWith(AgentEnrolment.SaAgent), Some(saved))

        running(app) {
          val result = post(app, Some("CT"))

          status(result) mustEqual FORBIDDEN
          contentAsString(result) must include("You need to activate Corporation Tax for agents first")
          verify(sessionRepository, never()).set(any())
        }
      }

      Seq(
        ("SA", AgentService.SA, "self-assessment"),
        ("CT", AgentService.CT, "corporation-tax"),
        ("PAYE", AgentService.PAYE, "paye"),
        ("CIS", AgentService.CIS, "construction-industry-scheme"),
        ("PAYERS", AgentService.ERS, "employment-related-securities"),
        ("EUVAT", AgentService.EUVAT, "vat-eu-refunds"),
        ("NOVA", AgentService.NOVA, "notification-of-vehicle-arrivals"),
        ("MOSS", AgentService.MOSS, "moss-union"),
        ("MOSSNU", AgentService.MOSSNU, "moss-non-union"),
        ("MGD", AgentService.MGD, "machine-games-duty")
      ).foreach { case (code, service, slug) =>
        s"must save $code and redirect to the $slug client details form" in {

          val (connector, sessionRepository) = mocks()
          val app = application(connector, sessionRepository, userAnswers = Some(emptyUserAnswers))

          running(app) {
            val result = post(app, Some(code))

            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual (
              if (code == "SA") saRoutes.RequestAuthorisationSaUTRController.onPageLoad(models.NormalMode).url
              else if (code == "CT") ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(models.NormalMode).url
              else if (code == "PAYE") payeRoutes.RequestAuthorisationPayeEmpRefController.onPageLoad(models.NormalMode).url
              else if (code == "CIS") cisRoutes.RequestAuthorisationCisEmpRefController.onPageLoad(models.NormalMode).url
              else if (code == "PAYERS") ersRoutes.RequestAuthorisationErsEmpRefController.onPageLoad(models.NormalMode).url
              else s"${requestRoutes.RequestAuthorisationStartController.onPageLoad().url}/$slug/client-details"
            )

            val saved = savedAnswers(sessionRepository)
            saved.get(RequestServicePage).value mustEqual service
            saved.data mustEqual Json.obj("request" -> Json.obj("service" -> code))
          }
        }
      }

      "must create the session when there is no saved data" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = None)

        running(app) {
          status(post(app, Some("CT"))) mustEqual SEE_OTHER

          val saved = savedAnswers(sessionRepository)
          saved.id mustEqual "id"
          saved.data mustEqual Json.obj("request" -> Json.obj("service" -> "CT"))
        }
      }

      "must remove the client details, and keep any other data, when the service changes" in {

        val existing = UserAnswers("id", Json.obj(
          "request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1234567890")),
          "other"   -> Json.obj("keep" -> true)
        ))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(existing))

        running(app) {
          status(post(app, Some("CT"))) mustEqual SEE_OTHER

          savedAnswers(sessionRepository).data mustEqual Json.obj(
            "request" -> Json.obj("service" -> "CT"),
            "other"   -> Json.obj("keep" -> true)
          )
        }
      }

      "must keep the client details when the same service is selected again" in {

        val existing = UserAnswers("id", Json.obj(
          "request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1234567890"))
        ))

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, userAnswers = Some(existing))

        running(app) {
          status(post(app, Some("SA"))) mustEqual SEE_OTHER

          savedAnswers(sessionRepository).data mustEqual existing.data
        }
      }

      "must not call the backend" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository)

        running(app) {
          status(post(app, Some("SA"))) mustEqual SEE_OTHER

          verifyNoInteractions(connector)
        }
      }
    }
  }
}
