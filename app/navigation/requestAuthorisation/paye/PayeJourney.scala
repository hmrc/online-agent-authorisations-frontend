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

package navigation.requestAuthorisation.paye

import controllers.requestAuthorisation.paye.routes
import forms.requestAuthorisation.paye.{RequestAuthorisationPayeAORefFormProvider, RequestAuthorisationPayeEmpRefFormProvider, RequestAuthorisationPayeClientRefFormProvider}
import models.requestAuthorisation.paye.PayeClientDetails
import models.requests.AgentDetails
import models.{AgentService, CheckMode, Mode, NormalMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.paye.*
import play.api.data.Form
import play.api.mvc.Call

import javax.inject.{Inject, Singleton}

@Singleton
class PayeJourney @Inject()(
                             empRefFormProvider: RequestAuthorisationPayeEmpRefFormProvider,
                             aoRefFormProvider: RequestAuthorisationPayeAORefFormProvider,
                             clientRefFormProvider: RequestAuthorisationPayeClientRefFormProvider
                           ) {

  val service: AgentService = AgentService.PAYE

  val pages: Seq[Page] = Seq(
    RequestAuthorisationPayeEmpRefPage,
    RequestAuthorisationPayeAORefPage,
    RequestAuthorisationPayeRefNeededPage,
    RequestAuthorisationPayeClientRefPage
  )
  
  def firstPage: Call = routes.RequestAuthorisationPayeEmpRefController.onPageLoad(NormalMode)

  def checkYourAnswers: Call = routes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad()

  def pageUrl(page: Page, mode: Mode): Call = page match {
    case RequestAuthorisationPayeEmpRefPage    => routes.RequestAuthorisationPayeEmpRefController.onPageLoad(mode)
    case RequestAuthorisationPayeAORefPage     => routes.RequestAuthorisationPayeAORefController.onPageLoad(mode)
    case RequestAuthorisationPayeRefNeededPage => routes.RequestAuthorisationPayeRefNeededController.onPageLoad(mode)
    case _                                     => routes.RequestAuthorisationPayeClientRefController.onPageLoad(mode)
  }

  def isPaye(answers: UserAnswers): Boolean =
    answers.get(RequestServicePage).contains(service)

  def start(answers: UserAnswers): UserAnswers =
    if (isPaye(answers)) answers
    else answers.remove(RequestClientDetailsPage).flatMap(_.set(RequestServicePage, service)).get

  def isAsked(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationPayeClientRefPage => answers.get(RequestAuthorisationPayeRefNeededPage).contains(true)
    case _                                     => true
  }

  private def isAnswered(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationPayeEmpRefPage    => RequestAuthorisationPayeEmpRefPage.get(answers).isDefined
    case RequestAuthorisationPayeAORefPage     => answers.get(RequestAuthorisationPayeAORefPage).isDefined
    case RequestAuthorisationPayeRefNeededPage => answers.get(RequestAuthorisationPayeRefNeededPage).isDefined
    case _                                     => answers.get(RequestAuthorisationPayeClientRefPage).isDefined
  }

  private def askedPages(answers: UserAnswers): Seq[Page] =
    pages.filter(isAsked(_, answers))

  def firstUnanswered(answers: UserAnswers): Option[Page] =
    askedPages(answers).find(!isAnswered(_, answers))

  def canOpen(page: Page, answers: UserAnswers): Boolean =
    page == RequestAuthorisationPayeEmpRefPage || (
      isPaye(answers) &&
        isAsked(page, answers) &&
        askedPages(answers).takeWhile(_ != page).forall(isAnswered(_, answers))
    )

  def canCheckAnswers(answers: UserAnswers): Boolean =
    isPaye(answers) && firstUnanswered(answers).isEmpty

  def nextPage(page: Page, mode: Mode, answers: UserAnswers): Call = mode match {
    case NormalMode =>
      askedPages(answers).dropWhile(_ != page).drop(1).headOption.fold(checkYourAnswers)(pageUrl(_, NormalMode))
    case CheckMode =>
      firstUnanswered(answers).fold(checkYourAnswers)(pageUrl(_, CheckMode))
  }

  def previousPage(page: Page, mode: Mode, answers: UserAnswers, agent: AgentDetails): Call = mode match {
    case CheckMode => checkYourAnswers
    case NormalMode =>
      askedPages(answers).takeWhile(_ != page).lastOption match {
        case Some(previous)                                  => pageUrl(previous, NormalMode)
        case None if agent.requestableServices.length > 1    => controllers.requestAuthorisation.routes.RequestAuthorisationServiceSelectController.onPageLoad()
        case None                                            => controllers.requestAuthorisation.routes.RequestAuthorisationStartController.onPageLoad()
      }
  }

  def checkYourAnswersBack(answers: UserAnswers): Call =
    askedPages(answers).lastOption.fold(firstPage)(pageUrl(_, NormalMode))

  private val empRefForm: Form[String]    = empRefFormProvider()
  private val aoRefForm: Form[String]     = aoRefFormProvider()
  private val clientRefForm: Form[String] = clientRefFormProvider()

  def clientDetails(answers: UserAnswers): Either[Call, PayeClientDetails] = {

    def checked(page: Page, stored: Option[String], form: Form[String]): Either[Call, String] =
      stored match {
        case None         => Left(pageUrl(page, NormalMode))
        case Some(stored) => form.bind(Map("value" -> stored)).fold(_ => Left(pageUrl(page, CheckMode)), Right(_))
      }

    if (!isPaye(answers)) {
      Left(firstPage)
    } else {
      for {
        empRef     <- checked(RequestAuthorisationPayeEmpRefPage, RequestAuthorisationPayeEmpRefPage.get(answers), empRefForm)
        acctOffRef <- checked(RequestAuthorisationPayeAORefPage, answers.get(RequestAuthorisationPayeAORefPage), aoRefForm)
        refNeeded  <- answers.get(RequestAuthorisationPayeRefNeededPage).toRight(pageUrl(RequestAuthorisationPayeRefNeededPage, NormalMode))
        clientRef  <- if (refNeeded) checked(RequestAuthorisationPayeClientRefPage, answers.get(RequestAuthorisationPayeClientRefPage), clientRefForm).map(Some(_)) else Right(None)
      } yield {
        val (taxOffNo, employerRef) = empRef.span(_ != '/')
        PayeClientDetails(taxOffNo, employerRef.drop(1), acctOffRef, clientRef)
      }
    }
  }
}
