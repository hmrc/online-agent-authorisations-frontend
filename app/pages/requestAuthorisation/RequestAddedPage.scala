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

package pages.requestAuthorisation

import models.requestAuthorisation.RequestAdded
import pages.QuestionPage
import play.api.libs.json.JsPath

/**
 * The request that was just added (`requestAdded`). Kept outside the `request` section,
 * which is cleared once the request is added, and cleared on the AC1 landing page.
 */
case object RequestAddedPage extends QuestionPage[RequestAdded] {

  override def path: JsPath = JsPath \ toString

  override def toString: String = "requestAdded"
}
