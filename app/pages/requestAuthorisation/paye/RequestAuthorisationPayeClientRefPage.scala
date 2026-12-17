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

import pages.{QuestionPage, RequestClientDetailsPage}
import play.api.libs.json.JsPath

/** The agent's own reference for the client (`request.clientDetails.clientRef`), only asked when they want one. */
case object RequestAuthorisationPayeClientRefPage extends QuestionPage[String] {

  override def path: JsPath = RequestClientDetailsPage.path \ toString

  override def toString: String = "clientRef"
}
