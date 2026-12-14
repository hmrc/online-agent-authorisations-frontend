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

package controllers.requestAuthorisation.ct

import config.FrontendAppConfig
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.*
import controllers.agentAuthorisation.OaaUrls
import forms.requestAuthorisation.ct.RequestAuthorisationCtReferenceFormProvider
import models.{AgentService, GetItemsResponse, Mode, UserAnswers}
import navigation.Navigator
import navigation.requestAuthorisation.ct.CtJourney
import pages.requestAuthorisation.ct.RequestAuthorisationCtReferencePage
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.requestAuthorisation.ct.RequestAuthorisationCtReferenceView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationCtReferenceController @Inject()(
                                        override val messagesApi: MessagesApi,
                                        val controllerComponents: MessagesControllerComponents,
                                        sessionRepository: SessionRepository,
                                        identify: IdentifierAction,
                                        getData: DataRetrievalAction,
                                        serviceRequired: ServiceRequiredActionProvider,
                                        ctJourney: CtJourney,
                                        connector: OnlineAgentAuthorisationsConnector,
                                        appConfig: FrontendAppConfig,
                                        formProvider: RequestAuthorisationCtReferenceFormProvider,
                                        view: RequestAuthorisationCtReferenceView,
                                        navigator: Navigator
                                    )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  lazy val form: Form[String] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CT)).async { implicit request =>
    connector
      .getItems(request.agentCode, GetItemsResponse.Unsubmitted, startCount = 0, incCount = appConfig.maxUnsubmittedRequests)
      .map { items =>
        if (items.totalItems >= appConfig.maxUnsubmittedRequests) {
          logger.info(s"[RequestAuthorisationCtReferenceController] Agent has ${items.totalItems} unsubmitted requests, the limit is ${appConfig.maxUnsubmittedRequests}")
          Redirect(OaaUrls.limitReached)
        } else {
          val answers     = ctJourney.start(request.userAnswers.getOrElse(UserAnswers(request.userId)))
          val backLinkUrl = ctJourney.previousPage(RequestAuthorisationCtReferencePage, mode, answers, request.agent).url

          answers.get(RequestAuthorisationCtReferencePage) match {
            case None        => Ok(view(form, mode, backLinkUrl))
            case Some(value) => Ok(view(form.fill(value), mode, backLinkUrl))
          }
        }
      }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CT)).async { implicit request =>
    val answers = ctJourney.start(request.userAnswers.getOrElse(UserAnswers(request.userId)))

    form
      .bindFromRequest()
      .fold(
        formWithErrors =>
          Future.successful(BadRequest(view(formWithErrors, mode, ctJourney.previousPage(RequestAuthorisationCtReferencePage, mode, answers, request.agent).url))),
        value =>
          for {
            updatedAnswers <- Future.fromTry(answers.set(RequestAuthorisationCtReferencePage, value))
            _              <- sessionRepository.set(updatedAnswers)
          } yield Redirect(navigator.nextPage(RequestAuthorisationCtReferencePage, mode, updatedAnswers))
      )
  }
}
