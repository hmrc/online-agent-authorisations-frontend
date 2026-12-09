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

package controllers.agentAuthorisation.requestAuthorisation.sa

import controllers.requestAuthorisation.sa.routes as saRoutes
import controllers.agentAuthorisation.SaJourneySpecBase
import models.NormalMode
import play.api.libs.json.{JsBoolean, JsString}
import play.api.test.Helpers.*


class RequestAuthorisationSaPostcodeControllerSpec extends SaJourneySpecBase {

  private def url(mode: models.Mode) = saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(mode).url
  private val before = detailsUpTo("utr", "ninoNeeded", "abroad")

  "RequestAuthorisationSaPostcode Controller" - {

    behave like saQuestionPage(
      pageUrl  = url,
      field    = "postCode",
      before   = before,
      valid    = ("  TF3 4ER ", JsString("TF3 4ER"), saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(NormalMode).url),
      invalid  = Seq(
        None                -> "Enter your client’s postcode",
        Some("  ")          -> "Enter your client’s postcode",
        Some("TF3 4ER!")    -> "Enter your client’s postcode in the correct format",
        Some("TF3 4ER 1234") -> "Enter your client’s postcode in the correct format"
      ),
      heading  = "What is your client’s postcode?",
      previous = saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "TF3 4ER")

    "must redirect to page 1 when the client lives abroad" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(saAnswers(before + ("abroad" -> JsBoolean(true)))))

      running(app) {
        redirectLocation(get(app, url(NormalMode))).value mustEqual saRoutes.RequestAuthorisationSaUTRController.onPageLoad(NormalMode).url
      }
    }
  }
}
