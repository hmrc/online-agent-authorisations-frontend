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

package controllers.actions

import models.AgentService
import models.requests.OptionalDataRequest
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.Results.Forbidden
import play.api.mvc.{ActionRefiner, Result}
import views.html.agentAuthorisation.ServiceNotActivatedView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

/** Lets the agent in only when they hold an agent reference for the service; otherwise the 403 activate page. No backend call. */
class ServiceRequiredActionProvider @Inject()(
                                               view: ServiceNotActivatedView,
                                               override val messagesApi: MessagesApi
                                             )(implicit ec: ExecutionContext) extends I18nSupport with Logging {

  def apply(service: AgentService): ActionRefiner[OptionalDataRequest, OptionalDataRequest] =
    new ActionRefiner[OptionalDataRequest, OptionalDataRequest] {

      override protected def refine[A](request: OptionalDataRequest[A]): Future[Either[Result, OptionalDataRequest[A]]] =
        if (request.agentReference(service).isDefined) {
          Future.successful(Right(request))
        } else {
          logger.info(s"[ServiceRequiredAction] Agent has no agent reference for ${service.code}")
          Future.successful(Left(Forbidden(view(service)(request, request2Messages(request)))))
        }

      override protected def executionContext: ExecutionContext = ec
    }
}
