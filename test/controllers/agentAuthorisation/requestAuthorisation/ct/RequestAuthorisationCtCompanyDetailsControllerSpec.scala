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

import controllers.agentAuthorisation.CtJourneySpecBase
import controllers.requestAuthorisation.ct.routes as ctRoutes
import models.{CheckMode, NormalMode}
import play.api.libs.json.{JsObject, JsString, Json}
import play.api.test.Helpers.*

class RequestAuthorisationCtCompanyDetailsControllerSpec extends CtJourneySpecBase {

  private def url(mode: models.Mode) = ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(mode).url
  private val before   = detailsUpTo("ctr")
  private val allBoxes = testClient + ("crn" -> JsString("54100183"))

  "RequestAuthorisationCtCompanyDetails Controller" - {

    behave like ctQuestionPage(
      pageUrl  = url,
      field    = "ctKnownFact",
      before   = before,
      valid    = ("postCode", JsString("postCode"), ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(NormalMode).url),
      invalid  = Seq(
        None         -> "Select which of these you can give us",
        Some("both") -> "Select which of these you can give us"
      ),
      heading  = "Which of these can you give us?",
      previous = ctRoutes.RequestAuthorisationCtReferenceController.onPageLoad(NormalMode).url
    )

    behave like laterPage(url(NormalMode), before, "crn")

    "must show the hint and the three answers, with or before the last" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(before)))

      running(app) {
        val content = contentAsString(get(app, url(NormalMode)))

        content must include("We need one of these to identify the company")
        """(?s)Company Registration Number.*Registered office postcode.*govuk-radios__divider">or<.*The company is registered abroad""".r
          .findFirstIn(content) mustBe defined
      }
    }

    Seq[(String, String, JsObject)](
      ("crn", ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(NormalMode).url, allBoxes - "postCode"),
      ("postCode", ctRoutes.RequestAuthorisationCtPostcodeController.onPageLoad(NormalMode).url, allBoxes - "crn"),
      ("abroad", ctRoutes.RequestAuthorisationCtRefNeededController.onPageLoad(NormalMode).url, allBoxes - "crn" - "postCode")
    ).foreach { case (value, next, kept) =>
      s"must clear the other saved boxes and go to the right page for $value" in {

        val (connector, sessionRepository) = mocks()
        val app = application(connector, sessionRepository, Some(ctAnswers(allBoxes)))

        running(app) {
          redirectLocation(post(app, url(NormalMode), Some(value))).value mustEqual next
          savedClientDetails(sessionRepository) mustEqual kept + ("ctKnownFact" -> JsString(value))
        }
      }
    }

    "must ask for the Company Registration Number in Check mode when changed to it" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("crn"))).value mustEqual ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(CheckMode).url
      }
    }

    "must go straight back to Check your answers in Check mode when changed to registered abroad" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(testClient)))

      running(app) {
        redirectLocation(post(app, url(CheckMode), Some("abroad"))).value mustEqual ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad().url
      }
    }

    "must ask again when the saved answer is not one we know" in {

      val (connector, sessionRepository) = mocks()
      val app = application(connector, sessionRepository, Some(ctAnswers(before ++ Json.obj("ctKnownFact" -> "nope"))))

      running(app) {
        val result = get(app, url(NormalMode))

        status(result) mustEqual OK
        contentAsString(result) must not include " checked"
      }
    }
  }
}
