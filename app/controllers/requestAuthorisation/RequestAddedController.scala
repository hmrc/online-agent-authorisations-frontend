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
import pages.requestAuthorisation.RequestAddedPage
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.requestAuthorisation.RequestAddedView

import javax.inject.{Inject, Singleton}

/** Request added: one success page for every service's journey, filled from what the journey saved. */
@Singleton
class RequestAddedController @Inject()(
                                        override val messagesApi: MessagesApi,
                                        val controllerComponents: MessagesControllerComponents,
                                        identify: IdentifierAction,
                                        getData: DataRetrievalAction,
                                        view: RequestAddedView
                                      ) extends FrontendBaseController with I18nSupport {

  def onPageLoad(): Action[AnyContent] = (identify andThen getData) { implicit request =>
    request.userAnswers.flatMap(_.get(RequestAddedPage)) match {
      case Some(requestAdded) => Ok(view(requestAdded))
      // Nothing was just added (opened directly, or the session moved on): go to the landing page
      case None               => Redirect(controllers.routes.AuthorisationsController.onPageLoad())
    }
  }
}
