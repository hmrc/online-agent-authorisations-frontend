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

package navigation.requestAuthorisation.ers

import controllers.requestAuthorisation.ers.routes
import forms.requestAuthorisation.ers.{RequestAuthorisationErsAORefFormProvider, RequestAuthorisationErsEmpRefFormProvider}
import models.requestAuthorisation.ers.ErsClientDetails
import models.requests.AgentDetails
import models.{AgentService, CheckMode, Mode, NormalMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.ers.*
import play.api.data.Form
import play.api.mvc.Call

import javax.inject.{Inject, Singleton}

/** Employment Related Securities asks the same two questions of every client, with no reference of the agent's own. */
@Singleton
class ErsJourney @Inject()(
                             empRefFormProvider: RequestAuthorisationErsEmpRefFormProvider,
                             aoRefFormProvider: RequestAuthorisationErsAORefFormProvider
                           ) {

  val service: AgentService = AgentService.ERS

  val pages: Seq[Page] = Seq(
    RequestAuthorisationErsEmpRefPage,
    RequestAuthorisationErsAORefPage
  )

  def firstPage: Call = routes.RequestAuthorisationErsEmpRefController.onPageLoad(NormalMode)

  def checkYourAnswers: Call = routes.RequestAuthorisationErsCheckYourAnswersController.onPageLoad()

  def pageUrl(page: Page, mode: Mode): Call = page match {
    case RequestAuthorisationErsEmpRefPage => routes.RequestAuthorisationErsEmpRefController.onPageLoad(mode)
    case _                                 => routes.RequestAuthorisationErsAORefController.onPageLoad(mode)
  }

  def isErs(answers: UserAnswers): Boolean =
    answers.get(RequestServicePage).contains(service)

  def start(answers: UserAnswers): UserAnswers =
    if (isErs(answers)) answers
    else answers.remove(RequestClientDetailsPage).flatMap(_.set(RequestServicePage, service)).get

  private def isAnswered(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationErsEmpRefPage => RequestAuthorisationErsEmpRefPage.get(answers).isDefined
    case _                                 => answers.get(RequestAuthorisationErsAORefPage).isDefined
  }

  def firstUnanswered(answers: UserAnswers): Option[Page] =
    pages.find(!isAnswered(_, answers))

  def canOpen(page: Page, answers: UserAnswers): Boolean =
    page == RequestAuthorisationErsEmpRefPage || (
      isErs(answers) && pages.takeWhile(_ != page).forall(isAnswered(_, answers))
    )

  def canCheckAnswers(answers: UserAnswers): Boolean =
    isErs(answers) && firstUnanswered(answers).isEmpty

  def nextPage(page: Page, mode: Mode, answers: UserAnswers): Call = mode match {
    case NormalMode =>
      pages.dropWhile(_ != page).drop(1).headOption.fold(checkYourAnswers)(pageUrl(_, NormalMode))
    case CheckMode =>
      firstUnanswered(answers).fold(checkYourAnswers)(pageUrl(_, CheckMode))
  }

  def previousPage(page: Page, mode: Mode, agent: AgentDetails): Call = mode match {
    case CheckMode => checkYourAnswers
    case NormalMode =>
      pages.takeWhile(_ != page).lastOption match {
        case Some(previous)                               => pageUrl(previous, NormalMode)
        case None if agent.requestableServices.length > 1 => controllers.requestAuthorisation.routes.RequestAuthorisationServiceSelectController.onPageLoad()
        case None                                         => controllers.requestAuthorisation.routes.RequestAuthorisationStartController.onPageLoad()
      }
  }

  def checkYourAnswersBack: Call = pageUrl(RequestAuthorisationErsAORefPage, NormalMode)

  private val empRefForm: Form[String] = empRefFormProvider()
  private val aoRefForm: Form[String]  = aoRefFormProvider()

  def clientDetails(answers: UserAnswers): Either[Call, ErsClientDetails] = {

    def checked(page: Page, stored: Option[String], form: Form[String]): Either[Call, String] =
      stored match {
        case None         => Left(pageUrl(page, NormalMode))
        case Some(stored) => form.bind(Map("value" -> stored)).fold(_ => Left(pageUrl(page, CheckMode)), Right(_))
      }

    if (!isErs(answers)) {
      Left(firstPage)
    } else {
      for {
        empRef     <- checked(RequestAuthorisationErsEmpRefPage, RequestAuthorisationErsEmpRefPage.get(answers), empRefForm)
        acctOffRef <- checked(RequestAuthorisationErsAORefPage, answers.get(RequestAuthorisationErsAORefPage), aoRefForm)
      } yield {
        val (taxOffNo, employerRef) = empRef.span(_ != '/')
        ErsClientDetails(taxOffNo, employerRef.drop(1), acctOffRef)
      }
    }
  }
}
