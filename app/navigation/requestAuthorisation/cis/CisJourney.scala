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

package navigation.requestAuthorisation.cis

import controllers.requestAuthorisation.cis.routes
import forms.requestAuthorisation.cis.{RequestAuthorisationCisAORefFormProvider, RequestAuthorisationCisEmpRefFormProvider, RequestAuthorisationCisClientRefFormProvider}
import models.requestAuthorisation.cis.CisClientDetails
import models.requests.AgentDetails
import models.{AgentService, CheckMode, Mode, NormalMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.cis.*
import play.api.data.Form
import play.api.mvc.Call

import javax.inject.{Inject, Singleton}

@Singleton
class CisJourney @Inject()(
                             empRefFormProvider: RequestAuthorisationCisEmpRefFormProvider,
                             aoRefFormProvider: RequestAuthorisationCisAORefFormProvider,
                             clientRefFormProvider: RequestAuthorisationCisClientRefFormProvider
                           ) {

  val service: AgentService = AgentService.CIS

  val pages: Seq[Page] = Seq(
    RequestAuthorisationCisEmpRefPage,
    RequestAuthorisationCisAORefPage,
    RequestAuthorisationCisRefNeededPage,
    RequestAuthorisationCisClientRefPage
  )
  
  def firstPage: Call = routes.RequestAuthorisationCisEmpRefController.onPageLoad(NormalMode)

  def checkYourAnswers: Call = routes.RequestAuthorisationCisCheckYourAnswersController.onPageLoad()

  def pageUrl(page: Page, mode: Mode): Call = page match {
    case RequestAuthorisationCisEmpRefPage    => routes.RequestAuthorisationCisEmpRefController.onPageLoad(mode)
    case RequestAuthorisationCisAORefPage     => routes.RequestAuthorisationCisAORefController.onPageLoad(mode)
    case RequestAuthorisationCisRefNeededPage => routes.RequestAuthorisationCisRefNeededController.onPageLoad(mode)
    case _                                    => routes.RequestAuthorisationCisClientRefController.onPageLoad(mode)
  }

  def isCis(answers: UserAnswers): Boolean =
    answers.get(RequestServicePage).contains(service)

  def start(answers: UserAnswers): UserAnswers =
    if (isCis(answers)) answers
    else answers.remove(RequestClientDetailsPage).flatMap(_.set(RequestServicePage, service)).get

  def isAsked(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationCisClientRefPage => answers.get(RequestAuthorisationCisRefNeededPage).contains(true)
    case _                                    => true
  }

  private def isAnswered(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationCisEmpRefPage    => RequestAuthorisationCisEmpRefPage.get(answers).isDefined
    case RequestAuthorisationCisAORefPage     => answers.get(RequestAuthorisationCisAORefPage).isDefined
    case RequestAuthorisationCisRefNeededPage => answers.get(RequestAuthorisationCisRefNeededPage).isDefined
    case _                                    => answers.get(RequestAuthorisationCisClientRefPage).isDefined
  }

  private def askedPages(answers: UserAnswers): Seq[Page] =
    pages.filter(isAsked(_, answers))

  def firstUnanswered(answers: UserAnswers): Option[Page] =
    askedPages(answers).find(!isAnswered(_, answers))

  def canOpen(page: Page, answers: UserAnswers): Boolean =
    page == RequestAuthorisationCisEmpRefPage || (
      isCis(answers) &&
        isAsked(page, answers) &&
        askedPages(answers).takeWhile(_ != page).forall(isAnswered(_, answers))
    )

  def canCheckAnswers(answers: UserAnswers): Boolean =
    isCis(answers) && firstUnanswered(answers).isEmpty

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

  def clientDetails(answers: UserAnswers): Either[Call, CisClientDetails] = {

    def checked(page: Page, stored: Option[String], form: Form[String]): Either[Call, String] =
      stored match {
        case None         => Left(pageUrl(page, NormalMode))
        case Some(stored) => form.bind(Map("value" -> stored)).fold(_ => Left(pageUrl(page, CheckMode)), Right(_))
      }

    if (!isCis(answers)) {
      Left(firstPage)
    } else {
      for {
        empRef     <- checked(RequestAuthorisationCisEmpRefPage, RequestAuthorisationCisEmpRefPage.get(answers), empRefForm)
        acctOffRef <- checked(RequestAuthorisationCisAORefPage, answers.get(RequestAuthorisationCisAORefPage), aoRefForm)
        refNeeded  <- answers.get(RequestAuthorisationCisRefNeededPage).toRight(pageUrl(RequestAuthorisationCisRefNeededPage, NormalMode))
        clientRef  <- if (refNeeded) checked(RequestAuthorisationCisClientRefPage, answers.get(RequestAuthorisationCisClientRefPage), clientRefForm).map(Some(_)) else Right(None)
      } yield {
        val (taxOffNo, employerRef) = empRef.span(_ != '/')
        CisClientDetails(taxOffNo, employerRef.drop(1), acctOffRef, clientRef)
      }
    }
  }
}
