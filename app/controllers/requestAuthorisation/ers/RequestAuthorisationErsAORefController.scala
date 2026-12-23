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

package controllers.requestAuthorisation.ers

import controllers.actions.*
import forms.requestAuthorisation.ers.RequestAuthorisationErsAORefFormProvider
import models.{AgentService, Mode, UserAnswers}
import navigation.Navigator
import navigation.requestAuthorisation.ers.ErsJourney
import pages.requestAuthorisation.ers.RequestAuthorisationErsAORefPage
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.requestAuthorisation.ers.RequestAuthorisationErsAORefView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationErsAORefController @Inject()(
                                        override val messagesApi: MessagesApi,
                                        val controllerComponents: MessagesControllerComponents,
                                        sessionRepository: SessionRepository,
                                        identify: IdentifierAction,
                                        getData: DataRetrievalAction,
                                        serviceRequired: ServiceRequiredActionProvider,
                                        ersJourney: ErsJourney,
                                        formProvider: RequestAuthorisationErsAORefFormProvider,
                                        view: RequestAuthorisationErsAORefView,
                                        navigator: Navigator
                                    )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport {

  lazy val form: Form[String] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.ERS)) { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (!ersJourney.canOpen(RequestAuthorisationErsAORefPage, answers)) {
      Redirect(ersJourney.firstPage)
    } else {
      val backLinkUrl = ersJourney.previousPage(RequestAuthorisationErsAORefPage, mode, request.agent).url

      answers.get(RequestAuthorisationErsAORefPage) match {
        case None        => Ok(view(form, mode, backLinkUrl))
        case Some(value) => Ok(view(form.fill(value), mode, backLinkUrl))
      }
    }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.ERS)).async { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (!ersJourney.canOpen(RequestAuthorisationErsAORefPage, answers)) {
      Future.successful(Redirect(ersJourney.firstPage))
    } else {
      form
        .bindFromRequest()
        .fold(
          formWithErrors =>
            Future.successful(BadRequest(view(formWithErrors, mode, ersJourney.previousPage(RequestAuthorisationErsAORefPage, mode, request.agent).url))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(answers.set(RequestAuthorisationErsAORefPage, value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(navigator.nextPage(RequestAuthorisationErsAORefPage, mode, updatedAnswers))
        )
    }
  }
}
