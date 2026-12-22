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

package controllers.requestAuthorisation.cis

import controllers.actions.*
import forms.requestAuthorisation.cis.RequestAuthorisationCisRefNeededFormProvider
import models.{AgentService, Mode, UserAnswers}
import navigation.Navigator
import navigation.requestAuthorisation.cis.CisJourney
import pages.requestAuthorisation.cis.RequestAuthorisationCisRefNeededPage
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.requestAuthorisation.cis.RequestAuthorisationCisRefNeededView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationCisRefNeededController @Inject()(
                                        override val messagesApi: MessagesApi,
                                        val controllerComponents: MessagesControllerComponents,
                                        sessionRepository: SessionRepository,
                                        identify: IdentifierAction,
                                        getData: DataRetrievalAction,
                                        serviceRequired: ServiceRequiredActionProvider,
                                        cisJourney: CisJourney,
                                        formProvider: RequestAuthorisationCisRefNeededFormProvider,
                                        view: RequestAuthorisationCisRefNeededView,
                                        navigator: Navigator
                                    )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport {

  lazy val form: Form[Boolean] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CIS)) { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (!cisJourney.canOpen(RequestAuthorisationCisRefNeededPage, answers)) {
      Redirect(cisJourney.firstPage)
    } else {
      val backLinkUrl = cisJourney.previousPage(RequestAuthorisationCisRefNeededPage, mode, answers, request.agent).url

      answers.get(RequestAuthorisationCisRefNeededPage) match {
        case None        => Ok(view(form, mode, backLinkUrl))
        case Some(value) => Ok(view(form.fill(value), mode, backLinkUrl))
      }
    }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CIS)).async { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (!cisJourney.canOpen(RequestAuthorisationCisRefNeededPage, answers)) {
      Future.successful(Redirect(cisJourney.firstPage))
    } else {
      form
        .bindFromRequest()
        .fold(
          formWithErrors =>
            Future.successful(BadRequest(view(formWithErrors, mode, cisJourney.previousPage(RequestAuthorisationCisRefNeededPage, mode, answers, request.agent).url))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(answers.set(RequestAuthorisationCisRefNeededPage, value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(navigator.nextPage(RequestAuthorisationCisRefNeededPage, mode, updatedAnswers))
        )
    }
  }
}
