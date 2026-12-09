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

package navigation.requestAuthorisation.sa

import controllers.requestAuthorisation.sa.routes
import forms.requestAuthorisation.sa.{RequestAuthorisationSaClientRefFormProvider, RequestAuthorisationSaNIFormProvider, RequestAuthorisationSaPostcodeFormProvider, RequestAuthorisationSaUTRFormProvider}
import models.requestAuthorisation.sa.SaClientDetails
import models.requests.AgentDetails
import models.{AgentService, CheckMode, Mode, NormalMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.sa.*
import play.api.data.Form
import play.api.mvc.Call

import javax.inject.{Inject, Singleton}

@Singleton
class SaJourney @Inject()(
                           utrFormProvider: RequestAuthorisationSaUTRFormProvider,
                           ninoFormProvider: RequestAuthorisationSaNIFormProvider,
                           postcodeFormProvider: RequestAuthorisationSaPostcodeFormProvider,
                           clientRefFormProvider: RequestAuthorisationSaClientRefFormProvider
                         ) {

  val service: AgentService = AgentService.SA

  val pages: Seq[Page] = Seq(
    RequestAuthorisationSaUTRPage,
    RequestAuthorisationSaNINeededPage,
    RequestAuthorisationSaNIPage,
    RequestAuthorisationSaLiveAbroadPage,
    RequestAuthorisationSaPostcodePage,
    RequestAuthorisationSaRefNeededPage,
    RequestAuthorisationSaClientRefPage
  )

  // defs, not vals: Guice builds this class while the router is being built, before the
  // /online-agent-authorisations-frontend prefix is set, so a val would lose the prefix
  def firstPage: Call = routes.RequestAuthorisationSaUTRController.onPageLoad(NormalMode)

  def checkYourAnswers: Call = routes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad()

  def pageUrl(page: Page, mode: Mode): Call = page match {
    case RequestAuthorisationSaUTRPage        => routes.RequestAuthorisationSaUTRController.onPageLoad(mode)
    case RequestAuthorisationSaNINeededPage   => routes.RequestAuthorisationSaNINeededController.onPageLoad(mode)
    case RequestAuthorisationSaNIPage         => routes.RequestAuthorisationSaNIController.onPageLoad(mode)
    case RequestAuthorisationSaLiveAbroadPage => routes.RequestAuthorisationSaLiveAbroadController.onPageLoad(mode)
    case RequestAuthorisationSaPostcodePage   => routes.RequestAuthorisationSaPostcodeController.onPageLoad(mode)
    case RequestAuthorisationSaRefNeededPage  => routes.RequestAuthorisationSaRefNeededController.onPageLoad(mode)
    case _                                    => routes.RequestAuthorisationSaClientRefController.onPageLoad(mode)
  }

  def isSa(answers: UserAnswers): Boolean =
    answers.get(RequestServicePage).contains(service)

  def start(answers: UserAnswers): UserAnswers =
    if (isSa(answers)) answers
    else answers.remove(RequestClientDetailsPage).flatMap(_.set(RequestServicePage, service)).get

  def isAsked(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationSaNIPage        => answers.get(RequestAuthorisationSaNINeededPage).contains(true)
    case RequestAuthorisationSaPostcodePage  => answers.get(RequestAuthorisationSaLiveAbroadPage).contains(false)
    case RequestAuthorisationSaClientRefPage => answers.get(RequestAuthorisationSaRefNeededPage).contains(true)
    case _                                   => true
  }

  private def isAnswered(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationSaUTRPage        => answers.get(RequestAuthorisationSaUTRPage).isDefined
    case RequestAuthorisationSaNINeededPage   => answers.get(RequestAuthorisationSaNINeededPage).isDefined
    case RequestAuthorisationSaNIPage         => answers.get(RequestAuthorisationSaNIPage).isDefined
    case RequestAuthorisationSaLiveAbroadPage => answers.get(RequestAuthorisationSaLiveAbroadPage).isDefined
    case RequestAuthorisationSaPostcodePage   => answers.get(RequestAuthorisationSaPostcodePage).isDefined
    case RequestAuthorisationSaRefNeededPage  => answers.get(RequestAuthorisationSaRefNeededPage).isDefined
    case _                                    => answers.get(RequestAuthorisationSaClientRefPage).isDefined
  }

  private def askedPages(answers: UserAnswers): Seq[Page] =
    pages.filter(isAsked(_, answers))

  def firstUnanswered(answers: UserAnswers): Option[Page] =
    askedPages(answers).find(!isAnswered(_, answers))

  def canOpen(page: Page, answers: UserAnswers): Boolean =
    page == RequestAuthorisationSaUTRPage || (
      isSa(answers) &&
        isAsked(page, answers) &&
        askedPages(answers).takeWhile(_ != page).forall(isAnswered(_, answers))
    )

  def canCheckAnswers(answers: UserAnswers): Boolean =
    isSa(answers) && firstUnanswered(answers).isEmpty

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

  private val utrForm: Form[String]       = utrFormProvider()
  private val ninoForm: Form[String]      = ninoFormProvider()
  private val postcodeForm: Form[String]  = postcodeFormProvider()
  private val clientRefForm: Form[String] = clientRefFormProvider()


  def clientDetails(answers: UserAnswers): Either[Call, SaClientDetails] = {

    def checked(page: QuestionPage[String], form: Form[String]): Either[Call, String] =
      answers.get(page) match {
        case None         => Left(pageUrl(page, NormalMode))
        case Some(stored) => form.bind(Map("value" -> stored)).fold(_ => Left(pageUrl(page, CheckMode)), Right(_))
      }

    def answered(page: QuestionPage[Boolean]): Either[Call, Boolean] =
      answers.get(page).toRight(pageUrl(page, NormalMode))

    if (!isSa(answers)) {
      Left(firstPage)
    } else {
      for {
        utr       <- checked(RequestAuthorisationSaUTRPage, utrForm)
        ninoKnown <- answered(RequestAuthorisationSaNINeededPage)
        nino      <- if (ninoKnown) checked(RequestAuthorisationSaNIPage, ninoForm) else Right("")
        abroad    <- answered(RequestAuthorisationSaLiveAbroadPage)
        postCode  <- if (abroad) Right(None) else checked(RequestAuthorisationSaPostcodePage, postcodeForm).map(Some(_))
        refNeeded <- answered(RequestAuthorisationSaRefNeededPage)
        clientRef <- if (refNeeded) checked(RequestAuthorisationSaClientRefPage, clientRefForm).map(Some(_)) else Right(None)
      } yield SaClientDetails(utr, nino, abroad, postCode, clientRef)
    }
  }
}
