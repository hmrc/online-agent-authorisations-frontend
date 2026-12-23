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

import base.SpecBase
import controllers.actions.FakeIdentifierAction
import controllers.requestAuthorisation.ers.routes as ersRoutes
import controllers.requestAuthorisation.routes as requestRoutes
import models.requestAuthorisation.ers.ErsClientDetails
import models.{AgentEnrolment, AgentService, CheckMode, NormalMode, UserAnswers}
import pages.requestAuthorisation.ers.*
import play.api.libs.json.{JsObject, JsString, Json}

class ErsJourneySpec extends SpecBase {

  private val testClient = Json.obj("taxOffNo" -> "123", "employerRef" -> "AB12345", "acctOffRef" -> "123PA00123456")

  private def ers(details: JsObject): UserAnswers =
    UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "PAYERS", "clientDetails" -> details)))

  private val ersJourney = TestErsJourney()
  private val navigator  = new Navigator(TestSaJourney(), TestCtJourney(), TestPayeJourney(), TestCisJourney(), ersJourney)

  "ErsJourney" - {

    "start" - {

      "must keep the answers when the service is already PAYERS" in {
        val answers = ers(testClient)
        ersJourney.start(answers) mustBe answers
      }

      "must set request.service PAYERS and drop another service's client details" in {
        val sa = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1"))))
        ersJourney.start(sa).data mustBe Json.obj("request" -> Json.obj("service" -> "PAYERS"))
      }
    }

    "nextPage in Normal mode (through the Navigator)" - {

      "must follow the journey" in {
        navigator.nextPage(RequestAuthorisationErsEmpRefPage, NormalMode, ers(testClient)) mustBe ersRoutes.RequestAuthorisationErsAORefController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationErsAORefPage, NormalMode, ers(testClient)) mustBe ersRoutes.RequestAuthorisationErsCheckYourAnswersController.onPageLoad()
      }
    }

    "nextPage in Check mode (through the Navigator)" - {

      "must go to Check your answers when everything is answered" in {
        ersJourney.pages.foreach { page =>
          navigator.nextPage(page, CheckMode, ers(testClient)) mustBe ersRoutes.RequestAuthorisationErsCheckYourAnswersController.onPageLoad()
        }
      }

      "must go to the first page still to answer, in Check mode" in {
        navigator.nextPage(RequestAuthorisationErsEmpRefPage, CheckMode, ers(testClient - "acctOffRef")) mustBe ersRoutes.RequestAuthorisationErsAORefController.onPageLoad(CheckMode)
      }
    }

    "previousPage" - {

      "must go to AC3 from page 1 for an ERS agent, who always has more than one service, and AC2 with only one" in {
        val payeAgent = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.PAYE -> "P", AgentService.CIS -> "P", AgentService.ERS -> "P"))
        val one       = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.ERS -> "P"), activatedEnrolments = Seq(AgentEnrolment.PayeAgent))

        ersJourney.previousPage(RequestAuthorisationErsEmpRefPage, NormalMode, payeAgent) mustBe requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad()
        ersJourney.previousPage(RequestAuthorisationErsEmpRefPage, NormalMode, one) mustBe requestRoutes.RequestAuthorisationStartController.onPageLoad()
      }

      "must go to the page before" in {
        ersJourney.previousPage(RequestAuthorisationErsAORefPage, NormalMode, FakeIdentifierAction.agent) mustBe ersRoutes.RequestAuthorisationErsEmpRefController.onPageLoad(NormalMode)
      }

      "must go to Check your answers in Check mode" in {
        ersJourney.previousPage(RequestAuthorisationErsAORefPage, CheckMode, FakeIdentifierAction.agent) mustBe ersJourney.checkYourAnswers
      }

      "must go to the Accounts Office reference from Check your answers" in {
        ersJourney.checkYourAnswersBack mustBe ersRoutes.RequestAuthorisationErsAORefController.onPageLoad(NormalMode)
      }
    }

    "canOpen" - {

      "must always open page 1" in {
        ersJourney.canOpen(RequestAuthorisationErsEmpRefPage, UserAnswers("id")) mustBe true
      }

      "must open a later page only when every earlier page is answered" in {
        ersJourney.canOpen(RequestAuthorisationErsAORefPage, ers(Json.obj("taxOffNo" -> "123", "employerRef" -> "AB12345"))) mustBe true
        ersJourney.canOpen(RequestAuthorisationErsAORefPage, ers(Json.obj("taxOffNo" -> "123"))) mustBe false
      }
    }

    "clientDetails" - {

      "must give the checked details for the test client" in {
        ersJourney.clientDetails(ers(testClient)) mustBe Right(ErsClientDetails("123", "AB12345", "123PA00123456"))
      }

      "must keep a / in the tax office reference" in {
        ersJourney.clientDetails(ers(testClient + ("employerRef" -> JsString("AB/12")))).map(_.employerRef) mustBe Right("AB/12")
      }

      "must go to page 1 when request.service is not PAYERS" in {
        ersJourney.clientDetails(UserAnswers("id")) mustBe Left(ersJourney.firstPage)
      }
    }
  }
}
