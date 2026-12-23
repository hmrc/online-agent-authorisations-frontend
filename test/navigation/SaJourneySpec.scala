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

package navigation

import controllers.requestAuthorisation.sa.routes as saRoutes
import controllers.requestAuthorisation.routes as requestRoutes
import base.SpecBase
import controllers.actions.FakeIdentifierAction
import models.requestAuthorisation.sa.SaClientDetails
import models.{AgentEnrolment, CheckMode, NormalMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.sa.{RequestAuthorisationSaClientRefPage, RequestAuthorisationSaLiveAbroadPage, RequestAuthorisationSaNINeededPage, RequestAuthorisationSaNIPage, RequestAuthorisationSaPostcodePage, RequestAuthorisationSaRefNeededPage, RequestAuthorisationSaUTRPage}
import play.api.libs.json.{JsBoolean, JsObject, Json}

class SaJourneySpec extends SpecBase {

  private val testClient = Json.obj("utr" -> "1897676568", "ninoNeeded" -> false, "abroad" -> false, "postCode" -> "TF3 4ER", "refNeeded" -> true, "clientRef" -> "Joe SA")

  private def sa(details: JsObject): UserAnswers =
    UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> details)))

  private val saJourney = TestSaJourney()
  private val navigator = new Navigator(saJourney, TestCtJourney(), TestPayeJourney(), TestCisJourney(), TestErsJourney())

  "SaJourney" - {

    "start" - {

      "must keep the answers when the service is already SA" in {
        val answers = sa(testClient)
        saJourney.start(answers) mustBe answers
      }

      "must set request.service SA and drop another service's client details" in {
        val ct = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT", "clientDetails" -> Json.obj("crn" -> "1"))))
        saJourney.start(ct).data mustBe Json.obj("request" -> Json.obj("service" -> "SA"))
      }
    }

    "nextPage in Normal mode (through the Navigator)" - {

      "must follow the journey, skipping the postcode when abroad and the reference when not wanted" in {
        val abroad = sa(Json.obj("utr" -> "1", "ninoNeeded" -> false, "abroad" -> true, "refNeeded" -> false))

        navigator.nextPage(RequestAuthorisationSaUTRPage, NormalMode, abroad) mustBe saRoutes.RequestAuthorisationSaNINeededController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaNINeededPage, NormalMode, abroad) mustBe saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaLiveAbroadPage, NormalMode, abroad) mustBe saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaRefNeededPage, NormalMode, abroad) mustBe saRoutes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad()
      }

      "must ask for the National Insurance number when the agent knows it" in {
        val known = sa(Json.obj("utr" -> "1", "ninoNeeded" -> true))

        navigator.nextPage(RequestAuthorisationSaNINeededPage, NormalMode, known) mustBe saRoutes.RequestAuthorisationSaNIController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaNIPage, NormalMode, known) mustBe saRoutes.RequestAuthorisationSaLiveAbroadController.onPageLoad(NormalMode)
      }

      "must ask for the postcode and reference when needed" in {
        val answers = sa(testClient)

        navigator.nextPage(RequestAuthorisationSaLiveAbroadPage, NormalMode, answers) mustBe saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaPostcodePage, NormalMode, answers) mustBe saRoutes.RequestAuthorisationSaRefNeededController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaRefNeededPage, NormalMode, answers) mustBe saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationSaClientRefPage, NormalMode, answers) mustBe saRoutes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad()
      }
    }

    "nextPage in Check mode (through the Navigator)" - {

      "must go to Check your answers when everything is answered" in {
        saJourney.pages.foreach { page =>
          navigator.nextPage(page, CheckMode, sa(testClient)) mustBe saRoutes.RequestAuthorisationSaCheckYourAnswersController.onPageLoad()
        }
      }

      "must go to the first page still to answer, in Check mode" in {
        navigator.nextPage(RequestAuthorisationSaLiveAbroadPage, CheckMode, sa(testClient - "postCode")) mustBe
          saRoutes.RequestAuthorisationSaPostcodeController.onPageLoad(CheckMode)
      }
    }

    "previousPage" - {

      "must go to AC2 from page 1 when the agent has one service, and AC3 when more" in {
        val one  = FakeIdentifierAction.agent.copy(activatedEnrolments = Seq(AgentEnrolment.SaAgent))
        val many = FakeIdentifierAction.agent.copy(agentReferences = Map(models.AgentService.SA -> "S", models.AgentService.CT -> "C"))

        saJourney.previousPage(RequestAuthorisationSaUTRPage, NormalMode, sa(testClient), one) mustBe requestRoutes.RequestAuthorisationStartController.onPageLoad()
        saJourney.previousPage(RequestAuthorisationSaUTRPage, NormalMode, sa(testClient), many) mustBe requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad()
      }

      "must go to Check your answers in Check mode" in {
        saJourney.previousPage(RequestAuthorisationSaNIPage, CheckMode, sa(testClient), FakeIdentifierAction.agent) mustBe saJourney.checkYourAnswers
      }

      "must go to page 1 from Check your answers when nothing is asked yet" in {
        saJourney.checkYourAnswersBack(sa(testClient)) mustBe saRoutes.RequestAuthorisationSaClientRefController.onPageLoad(NormalMode)
      }
    }

    "canOpen" - {

      "must always open page 1" in {
        saJourney.canOpen(RequestAuthorisationSaUTRPage, UserAnswers("id")) mustBe true
      }

      "must open a later page only when every earlier page asked is answered" in {
        saJourney.canOpen(RequestAuthorisationSaRefNeededPage, sa(testClient - "clientRef")) mustBe true
        saJourney.canOpen(RequestAuthorisationSaRefNeededPage, sa(testClient - "ninoNeeded")) mustBe false
        saJourney.canOpen(RequestAuthorisationSaPostcodePage, sa(testClient + ("abroad" -> JsBoolean(true)))) mustBe false
      }
    }

    "clientDetails" - {

      "must give the checked details for the test client" in {
        saJourney.clientDetails(sa(testClient)) mustBe Right(SaClientDetails("1897676568", "", abroad = false, Some("TF3 4ER"), Some("Joe SA")))
      }

      "must leave out a postcode or reference that is saved but not asked" in {
        val details = testClient + ("abroad" -> JsBoolean(true)) + ("refNeeded" -> JsBoolean(false))
        saJourney.clientDetails(sa(details)) mustBe Right(SaClientDetails("1897676568", "", abroad = true, None, None))
      }

      "must go to page 1 when request.service is not SA" in {
        saJourney.clientDetails(UserAnswers("id")) mustBe Left(saJourney.firstPage)
      }
    }
  }
}
