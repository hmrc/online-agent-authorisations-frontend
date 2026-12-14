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

package navigation.requestAuthorisation.ct

import controllers.requestAuthorisation.ct.routes
import forms.requestAuthorisation.ct.{RequestAuthorisationCtCRNFormProvider, RequestAuthorisationCtClientRefFormProvider, RequestAuthorisationCtPostcodeFormProvider, RequestAuthorisationCtReferenceFormProvider}
import models.requestAuthorisation.ct.{CtClientDetails, CtKnownFact}
import models.requests.AgentDetails
import models.{AgentService, CheckMode, Mode, NormalMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.ct.*
import play.api.data.Form
import play.api.mvc.Call

import javax.inject.{Inject, Singleton}

@Singleton
class CtJourney @Inject()(
                           referenceFormProvider: RequestAuthorisationCtReferenceFormProvider,
                           crnFormProvider: RequestAuthorisationCtCRNFormProvider,
                           postcodeFormProvider: RequestAuthorisationCtPostcodeFormProvider,
                           clientRefFormProvider: RequestAuthorisationCtClientRefFormProvider
                         ) {

  val service: AgentService = AgentService.CT

  val pages: Seq[Page] = Seq(
    RequestAuthorisationCtReferencePage,
    RequestAuthorisationCtCompanyDetailsPage,
    RequestAuthorisationCtCRNPage,
    RequestAuthorisationCtPostcodePage,
    RequestAuthorisationCtRefNeededPage,
    RequestAuthorisationCtClientRefPage
  )
  
  def firstPage: Call = routes.RequestAuthorisationCtReferenceController.onPageLoad(NormalMode)

  def checkYourAnswers: Call = routes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad()

  def pageUrl(page: Page, mode: Mode): Call = page match {
    case RequestAuthorisationCtReferencePage      => routes.RequestAuthorisationCtReferenceController.onPageLoad(mode)
    case RequestAuthorisationCtCompanyDetailsPage => routes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(mode)
    case RequestAuthorisationCtCRNPage            => routes.RequestAuthorisationCtCRNController.onPageLoad(mode)
    case RequestAuthorisationCtPostcodePage       => routes.RequestAuthorisationCtPostcodeController.onPageLoad(mode)
    case RequestAuthorisationCtRefNeededPage      => routes.RequestAuthorisationCtRefNeededController.onPageLoad(mode)
    case _                                        => routes.RequestAuthorisationCtClientRefController.onPageLoad(mode)
  }

  def isCt(answers: UserAnswers): Boolean =
    answers.get(RequestServicePage).contains(service)

  def start(answers: UserAnswers): UserAnswers =
    if (isCt(answers)) answers
    else answers.remove(RequestClientDetailsPage).flatMap(_.set(RequestServicePage, service)).get

  def isAsked(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationCtCRNPage       => answers.get(RequestAuthorisationCtCompanyDetailsPage).contains(CtKnownFact.Crn)
    case RequestAuthorisationCtPostcodePage  => answers.get(RequestAuthorisationCtCompanyDetailsPage).contains(CtKnownFact.Postcode)
    case RequestAuthorisationCtClientRefPage => answers.get(RequestAuthorisationCtRefNeededPage).contains(true)
    case _                                   => true
  }

  private def isAnswered(page: Page, answers: UserAnswers): Boolean = page match {
    case RequestAuthorisationCtReferencePage      => answers.get(RequestAuthorisationCtReferencePage).isDefined
    case RequestAuthorisationCtCompanyDetailsPage => answers.get(RequestAuthorisationCtCompanyDetailsPage).isDefined
    case RequestAuthorisationCtCRNPage            => answers.get(RequestAuthorisationCtCRNPage).isDefined
    case RequestAuthorisationCtPostcodePage       => answers.get(RequestAuthorisationCtPostcodePage).isDefined
    case RequestAuthorisationCtRefNeededPage      => answers.get(RequestAuthorisationCtRefNeededPage).isDefined
    case _                                        => answers.get(RequestAuthorisationCtClientRefPage).isDefined
  }

  private def askedPages(answers: UserAnswers): Seq[Page] =
    pages.filter(isAsked(_, answers))

  def firstUnanswered(answers: UserAnswers): Option[Page] =
    askedPages(answers).find(!isAnswered(_, answers))

  def canOpen(page: Page, answers: UserAnswers): Boolean =
    page == RequestAuthorisationCtReferencePage || (
      isCt(answers) &&
        isAsked(page, answers) &&
        askedPages(answers).takeWhile(_ != page).forall(isAnswered(_, answers))
    )

  def canCheckAnswers(answers: UserAnswers): Boolean =
    isCt(answers) && firstUnanswered(answers).isEmpty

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

  private val referenceForm: Form[String] = referenceFormProvider()
  private val crnForm: Form[String]       = crnFormProvider()
  private val postcodeForm: Form[String]  = postcodeFormProvider()
  private val clientRefForm: Form[String] = clientRefFormProvider()

  def clientDetails(answers: UserAnswers): Either[Call, CtClientDetails] = {

    def checked(page: QuestionPage[String], form: Form[String]): Either[Call, String] =
      answers.get(page) match {
        case None         => Left(pageUrl(page, NormalMode))
        case Some(stored) => form.bind(Map("value" -> stored)).fold(_ => Left(pageUrl(page, CheckMode)), Right(_))
      }

    if (!isCt(answers)) {
      Left(firstPage)
    } else {
      for {
        ctr       <- checked(RequestAuthorisationCtReferencePage, referenceForm)
        knownFact <- answers.get(RequestAuthorisationCtCompanyDetailsPage).toRight(pageUrl(RequestAuthorisationCtCompanyDetailsPage, NormalMode))
        crn       <- if (knownFact == CtKnownFact.Crn) checked(RequestAuthorisationCtCRNPage, crnForm).map(Some(_)) else Right(None)
        postCode  <- if (knownFact == CtKnownFact.Postcode) checked(RequestAuthorisationCtPostcodePage, postcodeForm).map(Some(_)) else Right(None)
        refNeeded <- answers.get(RequestAuthorisationCtRefNeededPage).toRight(pageUrl(RequestAuthorisationCtRefNeededPage, NormalMode))
        clientRef <- if (refNeeded) checked(RequestAuthorisationCtClientRefPage, clientRefForm).map(Some(_)) else Right(None)
      } yield CtClientDetails(ctr, crn, postCode, abroad = knownFact == CtKnownFact.Abroad, clientRef)
    }
  }
}
