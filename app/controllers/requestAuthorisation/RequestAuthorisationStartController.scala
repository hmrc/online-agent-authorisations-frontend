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

import config.FrontendAppConfig
import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.*
import controllers.agentAuthorisation.OaaUrls
import models.GetItemsResponse
import models.requests.{AgentDetails, OptionalDataRequest}
import pages.RequestServicePage
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Result}
import repositories.SessionRepository
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.agentAuthorisation.RequestAuthorisationStartView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RequestAuthorisationStartController @Inject()(
                                       override val messagesApi: MessagesApi,
                                       identify: IdentifierAction,
                                       getData: DataRetrievalAction,
                                       connector: OnlineAgentAuthorisationsConnector,
                                       sessionRepository: SessionRepository,
                                       appConfig: FrontendAppConfig,
                                       val controllerComponents: MessagesControllerComponents,
                                       view: RequestAuthorisationStartView
                                     )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  def onPageLoad: Action[AnyContent] = (identify andThen getData).async {
    implicit request =>
      withinRequestLimit(request.agent) {
        clearRequest(request).map { _ =>
          Ok(view(singleService = request.agent.requestServiceCount == 1))
        }
      }
  }

  def onSubmit: Action[AnyContent] = identify {
    Redirect(routes.RequestAuthorisationServiceSelectController.onPageLoad())
  }

  private def withinRequestLimit(agent: AgentDetails)(block: => Future[Result])(implicit hc: HeaderCarrier): Future[Result] =
    connector
      .getItems(agent.agentCode, GetItemsResponse.Unsubmitted, startCount = 0, incCount = appConfig.maxUnsubmittedRequests)
      .flatMap { items =>
        if (items.totalItems >= appConfig.maxUnsubmittedRequests) {
          logger.info(s"[RequestAuthorisationStartController] Agent has ${items.totalItems} unsubmitted requests, the limit is ${appConfig.maxUnsubmittedRequests}")
          Future.successful(Redirect(OaaUrls.unsubmittedRequests))
        } else {
          block
        }
      }

  private def clearRequest(request: OptionalDataRequest[?]): Future[Boolean] =
    request.userAnswers match {
      case Some(answers) => sessionRepository.set(answers.without(RequestServicePage.section))
      case None          => Future.successful(true)
    }
}
