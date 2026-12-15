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

package pages.requestAuthorisation.paye

import models.UserAnswers
import pages.{QuestionPage, RequestClientDetailsPage}
import play.api.libs.json.JsPath

import scala.util.{Success, Try}

/** Whether the agent wants to add their own reference (`request.clientDetails.refNeeded`). */
case object RequestAuthorisationPayeRefNeededPage extends QuestionPage[Boolean] {

  override def path: JsPath = RequestClientDetailsPage.path \ toString

  override def toString: String = "refNeeded"

  /** No clears any saved reference. */
  override def cleanup(value: Option[Boolean], userAnswers: UserAnswers): Try[UserAnswers] =
    if (value.contains(false)) userAnswers.remove(RequestAuthorisationPayeClientRefPage) else Success(userAnswers)
}
