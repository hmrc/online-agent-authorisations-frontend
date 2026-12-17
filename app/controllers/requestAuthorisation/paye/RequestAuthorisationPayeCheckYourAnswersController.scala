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

package controllers.requestAuthorisation.paye

import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.*
import controllers.agentAuthorisation.OaaUrls
import models.requestAuthorisation.{ClientIdentifier, RequestAdded}
import models.{AddItemRequest, AgentService, GetItemsResponse, UserAnswers}
import navigation.requestAuthorisation.paye.PayeJourney
import pages.requestAuthorisation.RequestAddedPage
import pages.{RequestDuplicatePage, RequestServicePage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.checkAnswers.requestAuthorisation.paye.RequestAuthorisationPayeCheckYourAnswersHelper
import views.html.requestAuthorisation.paye.RequestAuthorisationPayeCheckYourAnswersView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationPayeCheckYourAnswersController @Inject()(
                                                    override val messagesApi: MessagesApi,
                                                    val controllerComponents: MessagesControllerComponents,
                                                    sessionRepository: SessionRepository,
                                                    identify: IdentifierAction,
                                                    getData: DataRetrievalAction,
                                                    serviceRequired: ServiceRequiredActionProvider,
                                                    payeJourney: PayeJourney,
                                                    connector: OnlineAgentAuthorisationsConnector,
                                                    view: RequestAuthorisationPayeCheckYourAnswersView
                                                  )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  def onPageLoad(): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.PAYE)) { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (payeJourney.canCheckAnswers(answers)) {
      Ok(view(RequestAuthorisationPayeCheckYourAnswersHelper.summaryList(answers), payeJourney.checkYourAnswersBack(answers).url))
    } else {
      Redirect(payeJourney.firstPage)
    }
  }

  def onSubmit(): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.PAYE)).async { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    (payeJourney.clientDetails(answers), request.agentReference(AgentService.PAYE)) match {
      case (Left(page), _) =>
        logger.info(s"[RequestAuthorisationPayeCheckYourAnswersController][onSubmit] An answer is missing or invalid, going to ${page.url}")
        Future.successful(Redirect(page))

      case (Right(_), None) =>
        Future.failed(new IllegalStateException("[RequestAuthorisationPayeCheckYourAnswersController][onSubmit] Agent has no PAYE agent reference"))

      case (Right(details), Some(irAgentRef)) =>
        val addItemRequest = AddItemRequest(
          irAgentRef   = irAgentRef,
          service      = AgentService.PAYE.code,
          agentOwnRef  = details.clientRef,
          status       = GetItemsResponse.Unsubmitted,
          gwAgentId    = request.agentCode,
          knownFacts   = details.knownFacts,
          emailAddress = request.email,
          userId       = request.credentialId
        )

        connector.addItem(addItemRequest).flatMap { response =>
          if (response.isDuplicate) {
            logger.info("[RequestAuthorisationPayeCheckYourAnswersController][onSubmit] oaa-exb says the request already exists")
            for {
              updatedAnswers <- Future.fromTry(answers.set(RequestDuplicatePage, true))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(OaaUrls.alreadyRequested)
          } else {
            val requestAdded = RequestAdded(
              service     = AgentService.PAYE,
              identifiers = Seq(ClientIdentifier("requestAuthorisationPayeEmpRef.checkYourAnswersLabel", details.employerPayeReference),
                            ClientIdentifier("requestAuthorisationPayeAORef.checkYourAnswersLabel", details.acctOffRef)),
              clientRef   = details.clientRef
            )

            for {
              updatedAnswers <- Future.fromTry(answers.without(RequestServicePage.section).set(RequestAddedPage, requestAdded))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(controllers.requestAuthorisation.routes.RequestAddedController.onPageLoad())
          }
        }
    }
  }
}
