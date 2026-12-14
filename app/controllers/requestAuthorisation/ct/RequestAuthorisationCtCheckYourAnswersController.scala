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

import connectors.OnlineAgentAuthorisationsConnector
import controllers.actions.*
import controllers.agentAuthorisation.OaaUrls
import models.requestAuthorisation.{ClientIdentifier, RequestAdded}
import models.{AddItemRequest, AgentService, GetItemsResponse, UserAnswers}
import navigation.requestAuthorisation.ct.CtJourney
import pages.requestAuthorisation.RequestAddedPage
import pages.{RequestDuplicatePage, RequestServicePage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.checkAnswers.requestAuthorisation.ct.RequestAuthorisationCtCheckYourAnswersHelper
import views.html.requestAuthorisation.ct.RequestAuthorisationCtCheckYourAnswersView

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class RequestAuthorisationCtCheckYourAnswersController @Inject()(
                                                    override val messagesApi: MessagesApi,
                                                    val controllerComponents: MessagesControllerComponents,
                                                    sessionRepository: SessionRepository,
                                                    identify: IdentifierAction,
                                                    getData: DataRetrievalAction,
                                                    serviceRequired: ServiceRequiredActionProvider,
                                                    ctJourney: CtJourney,
                                                    connector: OnlineAgentAuthorisationsConnector,
                                                    view: RequestAuthorisationCtCheckYourAnswersView
                                                  )(implicit ec: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  def onPageLoad(): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CT)) { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    if (ctJourney.canCheckAnswers(answers)) {
      Ok(view(RequestAuthorisationCtCheckYourAnswersHelper.summaryList(answers), ctJourney.checkYourAnswersBack(answers).url))
    } else {
      Redirect(ctJourney.firstPage)
    }
  }

  def onSubmit(): Action[AnyContent] = (identify andThen getData andThen serviceRequired(AgentService.CT)).async { implicit request =>
    val answers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    (ctJourney.clientDetails(answers), request.agentReference(AgentService.CT)) match {
      case (Left(page), _) =>
        logger.info(s"[RequestAuthorisationCtCheckYourAnswersController][onSubmit] An answer is missing or invalid, going to ${page.url}")
        Future.successful(Redirect(page))

      case (Right(_), None) =>
        Future.failed(new IllegalStateException("[RequestAuthorisationCtCheckYourAnswersController][onSubmit] Agent has no CT agent reference"))

      case (Right(details), Some(irAgentRef)) =>
        val addItemRequest = AddItemRequest(
          irAgentRef   = irAgentRef,
          service      = AgentService.CT.code,
          agentOwnRef  = details.clientRef,
          status       = GetItemsResponse.Unsubmitted,
          gwAgentId    = request.agentCode,
          knownFacts   = details.knownFacts,
          emailAddress = request.email,
          userId       = request.credentialId
        )

        connector.addItem(addItemRequest).flatMap { response =>
          if (response.isDuplicate) {
            logger.info("[RequestAuthorisationCtCheckYourAnswersController][onSubmit] oaa-exb says the request already exists")
            for {
              updatedAnswers <- Future.fromTry(answers.set(RequestDuplicatePage, true))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(OaaUrls.alreadyRequested)
          } else {
            val requestAdded = RequestAdded(
              service     = AgentService.CT,
              identifiers = Seq(ClientIdentifier("requestAuthorisationCtReference.checkYourAnswersLabel", details.ctr)) ++
                            details.crn.map(ClientIdentifier("requestAuthorisationCtCRN.checkYourAnswersLabel", _)),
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
