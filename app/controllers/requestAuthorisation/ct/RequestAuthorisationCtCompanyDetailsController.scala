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

import controllers.actions.*
import forms.requestAuthorisation.ct.RequestAuthorisationCtCompanyDetailsFormProvider
import models.{AgentService, Mode, UserAnswers}
import models.requestAuthorisation.ct.CtKnownFact
import navigation.Navigator
import navigation.requestAuthorisation.ct.CtJourney
import pages.requestAuthorisation.ct.RequestAuthorisationCtCompanyDetailsPage
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.requestAuthorisation.ct.RequestAuthorisationCtCompanyDetailsView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationCtCompanyDetailsController @Inject()(
                                        override val messagesApi: MessagesApi,
                                        val controllerComponents: MessagesControllerComponents,
                                        sessionRepository: SessionRepository,
                                        identify: IdentifierAction,
                                        getData: DataRetrievalAction,
                                        serviceRequired: ServiceRequiredActionProvider,
                                        ctJourney: CtJourney,
                                        formProvider: RequestAuthorisationCtCompanyDetailsFormProvider,
                                        view: RequestAuthorisationCtCompanyDetailsView,
                                        navigator: Navigator
                                    )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport {

  lazy val form: Form[CtKnownFact] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CT)) { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (!ctJourney.canOpen(RequestAuthorisationCtCompanyDetailsPage, answers)) {
      Redirect(ctJourney.firstPage)
    } else {
      val backLinkUrl = ctJourney.previousPage(RequestAuthorisationCtCompanyDetailsPage, mode, answers, request.agent).url

      answers.get(RequestAuthorisationCtCompanyDetailsPage) match {
        case None        => Ok(view(form, mode, backLinkUrl))
        case Some(value) => Ok(view(form.fill(value), mode, backLinkUrl))
      }
    }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CT)).async { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (!ctJourney.canOpen(RequestAuthorisationCtCompanyDetailsPage, answers)) {
      Future.successful(Redirect(ctJourney.firstPage))
    } else {
      form
        .bindFromRequest()
        .fold(
          formWithErrors =>
            Future.successful(BadRequest(view(formWithErrors, mode, ctJourney.previousPage(RequestAuthorisationCtCompanyDetailsPage, mode, answers, request.agent).url))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(answers.set(RequestAuthorisationCtCompanyDetailsPage, value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(navigator.nextPage(RequestAuthorisationCtCompanyDetailsPage, mode, updatedAnswers))
        )
    }
  }
}
