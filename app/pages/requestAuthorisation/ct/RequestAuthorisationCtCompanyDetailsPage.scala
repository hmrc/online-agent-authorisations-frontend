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

package pages.requestAuthorisation.ct

import models.UserAnswers
import models.requestAuthorisation.ct.CtKnownFact
import pages.{QuestionPage, RequestClientDetailsPage}
import play.api.libs.json.JsPath

import scala.util.{Success, Try}

/** Which of these the agent can give us to identify the company (`request.clientDetails.ctKnownFact`). */
case object RequestAuthorisationCtCompanyDetailsPage extends QuestionPage[CtKnownFact] {

  override def path: JsPath = RequestClientDetailsPage.path \ toString

  override def toString: String = "ctKnownFact"

  /** Changing the answer clears the other saved box. */
  override def cleanup(value: Option[CtKnownFact], userAnswers: UserAnswers): Try[UserAnswers] = value match {
    case Some(CtKnownFact.Crn)      => userAnswers.remove(RequestAuthorisationCtPostcodePage)
    case Some(CtKnownFact.Postcode) => userAnswers.remove(RequestAuthorisationCtCRNPage)
    case Some(CtKnownFact.Abroad)   => userAnswers.remove(RequestAuthorisationCtCRNPage).flatMap(_.remove(RequestAuthorisationCtPostcodePage))
    case None                       => Success(userAnswers)
  }
}
