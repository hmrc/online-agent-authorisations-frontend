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

package controllers.requestAuthorisation

import controllers.actions.*
import controllers.agentAuthorisation.OaaUrls
import forms.RequestAuthorisationServiceSelectFormProvider
import models.requests.OptionalDataRequest
import models.{AgentService, UserAnswers}
import pages.{RequestClientDetailsPage, RequestServicePage}
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.agentAuthorisation.{RequestAuthorisationServiceSelectView, ServiceNotActivatedView}

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RequestAuthorisationServiceSelectController @Inject()(
                                       override val messagesApi: MessagesApi,
                                       sessionRepository: SessionRepository,
                                       identify: IdentifierAction,
                                       getData: DataRetrievalAction,
                                       formProvider: RequestAuthorisationServiceSelectFormProvider,
                                       val controllerComponents: MessagesControllerComponents,
                                       view: RequestAuthorisationServiceSelectView,
                                       notActivatedView: ServiceNotActivatedView
                                     )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  private val form: Form[AgentService] = formProvider()

  def onPageLoad: Action[AnyContent] = (identify andThen getData).async {
    implicit request =>
      request.agent.requestableServices match {
        case Seq(only) =>
          saveService(request, only).map(_ => Redirect(OaaUrls.clientDetails(only)))
        case services =>
          val preparedForm = request.userAnswers.flatMap(_.get(RequestServicePage)).filter(services.contains) match {
            case Some(service) => form.fill(service)
            case None          => form
          }

          Future.successful(Ok(view(preparedForm, services)))
      }
  }

  def onSubmit: Action[AnyContent] = (identify andThen getData).async {
    implicit request =>
      val services = request.agent.requestableServices

      form.bindFromRequest().fold(
        formWithErrors =>
          Future.successful(BadRequest(view(formWithErrors, services))),

        service =>
          if (services.contains(service)) {
            saveService(request, service).map(_ => Redirect(OaaUrls.clientDetails(service)))
          } else {
            logger.warn(s"[RequestAuthorisationServiceSelectController] Agent posted ${service.code}, which they have not activated")
            Future.successful(Forbidden(notActivatedView(service)))
          }
      )
  }

  private def saveService(request: OptionalDataRequest[?], service: AgentService): Future[Boolean] = {
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    val updated =
      if (answers.get(RequestServicePage).contains(service)) answers.set(RequestServicePage, service)
      else answers.remove(RequestClientDetailsPage).flatMap(_.set(RequestServicePage, service))

    Future.fromTry(updated).flatMap(sessionRepository.set)
  }
}
