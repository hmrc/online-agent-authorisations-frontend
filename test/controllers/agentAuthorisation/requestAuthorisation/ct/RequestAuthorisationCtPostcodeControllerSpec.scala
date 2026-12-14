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

package controllers.agentAuthorisation.requestAuthorisation.ct

import controllers.requestAuthorisation.ct.routes as ctRoutes
import controllers.agentAuthorisation.CtJourneySpecBase
import models.NormalMode
import play.api.libs.json.{JsString}
import play.api.test.Helpers.*


class RequestAuthorisationCtPostcodeControllerSpec extends CtJourneySpecBase {

  private def url(mode: models.Mode) = ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(mode).url
  private val before = detailsUpTo("ctr", "ctKnownFact")

  "RequestAuthorisationCtPostcode Controller" - {

    behave like ctQuestionPage(
      pageUrl  = url,
      field    = "postCode",
      before   = before,
      valid    = ("  TF3 4ER ", JsString("TF3 4ER"), ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(NormalMode).url),
      invalid  = Seq(
        None                -> "Enter the registered office postcode",
        Some("  ")          -> "Enter the registered office postcode",
        Some("TF3 4ER!")    -> "Enter the registered office postcode in the correct format",
        Some("TF3 4ER 1234") -> "Enter the registered office postcode in the correct format"
      ),
      heading  = "What is the registered office postcode?",
      previous = ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "TF3 4ER")

    "must redirect to page 1 when the company is registered abroad" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(before + ("ctKnownFact" -> JsString("abroad")))))

      running(app) {
        redirectLocation(get(app, url(NormalMode))).value mustEqual ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(NormalMode).url
      }
    }
  }
}
