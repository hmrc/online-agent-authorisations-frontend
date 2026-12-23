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
import controllers.requestAuthorisation.cis.routes as cisRoutes
import controllers.requestAuthorisation.routes as requestRoutes
import models.requestAuthorisation.cis.CisClientDetails
import models.{AgentEnrolment, AgentService, CheckMode, NormalMode, UserAnswers}
import pages.requestAuthorisation.cis.*
import play.api.libs.json.{JsBoolean, JsObject, JsString, Json}

class CisJourneySpec extends SpecBase {

  private val testClient = Json.obj("taxOffNo" -> "456", "employerRef" -> "CD67890", "acctOffRef" -> "456PB00654321", "refNeeded" -> true, "clientRef" -> "Joe CIS")
  private val noRef      = testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))

  private def cis(details: JsObject): UserAnswers =
    UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CIS", "clientDetails" -> details)))

  private val cisJourney = TestCisJourney()
  private val navigator   = new Navigator(TestSaJourney(), TestCtJourney(), TestPayeJourney(), cisJourney, TestErsJourney())

  "CisJourney" - {

    "start" - {

      "must keep the answers when the service is already CIS" in {
        val answers = cis(testClient)
        cisJourney.start(answers) mustBe answers
      }

      "must set request.service CIS and drop another service's client details" in {
        val sa = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1"))))
        cisJourney.start(sa).data mustBe Json.obj("request" -> Json.obj("service" -> "CIS"))
      }
    }

    "nextPage in Normal mode (through the Navigator)" - {

      "must follow the journey" in {
        navigator.nextPage(RequestAuthorisationCisEmpRefPage, NormalMode, cis(testClient)) mustBe cisRoutes.RequestAuthorisationCisAORefController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationCisAORefPage, NormalMode, cis(testClient)) mustBe cisRoutes.RequestAuthorisationCisRefNeededController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationCisRefNeededPage, NormalMode, cis(testClient)) mustBe cisRoutes.RequestAuthorisationCisClientRefController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationCisClientRefPage, NormalMode, cis(testClient)) mustBe cisRoutes.RequestAuthorisationCisCheckYourAnswersController.onPageLoad()
      }

      "must skip the reference when not wanted" in {
        navigator.nextPage(RequestAuthorisationCisRefNeededPage, NormalMode, cis(noRef)) mustBe cisRoutes.RequestAuthorisationCisCheckYourAnswersController.onPageLoad()
      }
    }

    "nextPage in Check mode (through the Navigator)" - {

      "must go to Check your answers when everything is answered" in {
        cisJourney.pages.foreach { page =>
          navigator.nextPage(page, CheckMode, cis(testClient)) mustBe cisRoutes.RequestAuthorisationCisCheckYourAnswersController.onPageLoad()
        }
      }

      "must go to the first page still to answer, in Check mode" in {
        navigator.nextPage(RequestAuthorisationCisRefNeededPage, CheckMode, cis(testClient - "clientRef")) mustBe cisRoutes.RequestAuthorisationCisClientRefController.onPageLoad(CheckMode)
      }
    }

    "previousPage" - {

      "must go to AC3 from page 1 for a CIS agent, who always has more than one service, and AC2 with only one" in {
        val payeAgent = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.PAYE -> "P", AgentService.CIS -> "P", AgentService.ERS -> "P"))
        val one       = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.CIS -> "P"), activatedEnrolments = Seq(AgentEnrolment.PayeAgent))

        cisJourney.previousPage(RequestAuthorisationCisEmpRefPage, NormalMode, cis(testClient), payeAgent) mustBe requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad()
        cisJourney.previousPage(RequestAuthorisationCisEmpRefPage, NormalMode, cis(testClient), one) mustBe requestRoutes.RequestAuthorisationStartController.onPageLoad()
      }

      "must go to the page before" in {
        cisJourney.previousPage(RequestAuthorisationCisRefNeededPage, NormalMode, cis(testClient), FakeIdentifierAction.agent) mustBe cisRoutes.RequestAuthorisationCisAORefController.onPageLoad(NormalMode)
      }

      "must go to Check your answers in Check mode" in {
        cisJourney.previousPage(RequestAuthorisationCisAORefPage, CheckMode, cis(testClient), FakeIdentifierAction.agent) mustBe cisJourney.checkYourAnswers
      }

      "must go to the last page asked from Check your answers" in {
        cisJourney.checkYourAnswersBack(cis(testClient)) mustBe cisRoutes.RequestAuthorisationCisClientRefController.onPageLoad(NormalMode)
        cisJourney.checkYourAnswersBack(cis(noRef)) mustBe cisRoutes.RequestAuthorisationCisRefNeededController.onPageLoad(NormalMode)
      }
    }

    "canOpen" - {

      "must always open page 1" in {
        cisJourney.canOpen(RequestAuthorisationCisEmpRefPage, UserAnswers("id")) mustBe true
      }

      "must open a later page only when it is asked and every earlier page is answered" in {
        cisJourney.canOpen(RequestAuthorisationCisAORefPage, cis(Json.obj("taxOffNo" -> "456", "employerRef" -> "CD67890"))) mustBe true
        cisJourney.canOpen(RequestAuthorisationCisAORefPage, cis(Json.obj("taxOffNo" -> "456"))) mustBe false
        cisJourney.canOpen(RequestAuthorisationCisClientRefPage, cis(noRef)) mustBe false
      }
    }

    "clientDetails" - {

      "must give the checked details for the test client" in {
        cisJourney.clientDetails(cis(testClient)) mustBe Right(CisClientDetails("456", "CD67890", "456PB00654321", Some("Joe CIS")))
      }

      "must keep a / in the tax office reference" in {
        cisJourney.clientDetails(cis(testClient + ("employerRef" -> JsString("AB/12")))).map(_.employerRef) mustBe Right("AB/12")
      }

      "must leave out a saved reference that is not asked" in {
        cisJourney.clientDetails(cis(noRef + ("clientRef" -> JsString("Joe CIS")))).map(_.clientRef) mustBe Right(None)
      }

      "must go to page 1 when request.service is not CIS" in {
        cisJourney.clientDetails(UserAnswers("id")) mustBe Left(cisJourney.firstPage)
      }
    }
  }
}
