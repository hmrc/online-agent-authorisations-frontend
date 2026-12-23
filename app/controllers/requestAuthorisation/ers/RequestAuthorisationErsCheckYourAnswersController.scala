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

import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.*
import controllers.agentAuthorisation.OaaUrls
import models.requestAuthorisation.{ClientIdentifier, RequestAdded}
import models.{AddItemRequest, AgentService, GetItemsResponse, UserAnswers}
import navigation.requestAuthorisation.ers.ErsJourney
import pages.requestAuthorisation.RequestAddedPage
import pages.{RequestDuplicatePage, RequestServicePage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.checkAnswers.requestAuthorisation.ers.RequestAuthorisationErsCheckYourAnswersHelper
import views.html.requestAuthorisation.ers.RequestAuthorisationErsCheckYourAnswersView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationErsCheckYourAnswersController @Inject()(
                                                    override val messagesApi: MessagesApi,
                                                    val controllerComponents: MessagesControllerComponents,
                                                    sessionRepository: SessionRepository,
                                                    identify: IdentifierAction,
                                                    getData: DataRetrievalAction,
                                                    serviceRequired: ServiceRequiredActionProvider,
                                                    ersJourney: ErsJourney,
                                                    connector: OnlineAgentAuthorisationsConnector,
                                                    view: RequestAuthorisationErsCheckYourAnswersView
                                                  )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  def onPageLoad(): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.ERS)) { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (ersJourney.canCheckAnswers(answers)) {
      Ok(view(RequestAuthorisationErsCheckYourAnswersHelper.summaryList(answers), ersJourney.checkYourAnswersBack.url))
    } else {
      Redirect(ersJourney.firstPage)
    }
  }

  def onSubmit(): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.ERS)).async { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    (ersJourney.clientDetails(answers), request.agentReference(AgentService.ERS)) match {
      case (Left(page), _) =>
        logger.info(s"[RequestAuthorisationErsCheckYourAnswersController][onSubmit] An answer is missing or invalid, going to ${page.url}")
        Future.successful(Redirect(page))

      case (Right(_), None) =>
        Future.failed(new IllegalStateException("[RequestAuthorisationErsCheckYourAnswersController][onSubmit] Agent has no PAYERS agent reference"))

      case (Right(details), Some(irAgentRef)) =>
        val addItemRequest = AddItemRequest(
          irAgentRef   = irAgentRef,
          service      = AgentService.ERS.code,
          agentOwnRef  = None,
          status       = GetItemsResponse.Unsubmitted,
          gwAgentId    = request.agentCode,
          knownFacts   = details.knownFacts,
          emailAddress = request.email,
          userId       = request.credentialId
        )

        connector.addItem(addItemRequest).flatMap { response =>
          if (response.isDuplicate) {
            logger.info("[RequestAuthorisationErsCheckYourAnswersController][onSubmit] oaa-exb says the request already exists")
            for {
              updatedAnswers <- Future.fromTry(answers.set(RequestDuplicatePage, true))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(OaaUrls.alreadyRequested)
          } else {
            val requestAdded = RequestAdded(
              service     = AgentService.ERS,
              identifiers = Seq(ClientIdentifier("requestAuthorisationErsEmpRef.checkYourAnswersLabel", details.employerPayeReference),
                            ClientIdentifier("requestAuthorisationErsAORef.checkYourAnswersLabel", details.acctOffRef)),
              clientRef   = None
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
