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
import controllers.requestAuthorisation.paye.routes as payeRoutes
import controllers.requestAuthorisation.routes as requestRoutes
import models.requestAuthorisation.paye.PayeClientDetails
import models.{AgentEnrolment, AgentService, CheckMode, NormalMode, UserAnswers}
import pages.requestAuthorisation.paye.*
import play.api.libs.json.{JsBoolean, JsObject, JsString, Json}

class PayeJourneySpec extends SpecBase {

  private val testClient = Json.obj("taxOffNo" -> "123", "employerRef" -> "AB12345", "acctOffRef" -> "123PA00123456", "refNeeded" -> true, "clientRef" -> "Joe PAYE")
  private val noRef      = testClient - "clientRef" + ("refNeeded" -> JsBoolean(false))

  private def paye(details: JsObject): UserAnswers =
    UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "PAYE", "clientDetails" -> details)))

  private val payeJourney = TestPayeJourney()
  private val navigator   = new Navigator(TestSaJourney(), TestCtJourney(), payeJourney, TestCisJourney(), TestErsJourney())

  "PayeJourney" - {

    "start" - {

      "must keep the answers when the service is already PAYE" in {
        val answers = paye(testClient)
        payeJourney.start(answers) mustBe answers
      }

      "must set request.service PAYE and drop another service's client details" in {
        val sa = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1"))))
        payeJourney.start(sa).data mustBe Json.obj("request" -> Json.obj("service" -> "PAYE"))
      }
    }

    "nextPage in Normal mode (through the Navigator)" - {

      "must follow the journey" in {
        navigator.nextPage(RequestAuthorisationPayeEmpRefPage, NormalMode, paye(testClient)) mustBe payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationPayeAORefPage, NormalMode, paye(testClient)) mustBe payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationPayeRefNeededPage, NormalMode, paye(testClient)) mustBe payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(NormalMode)
        navigator.nextPage(RequestAuthorisationPayeClientRefPage, NormalMode, paye(testClient)) mustBe payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad()
      }

      "must skip the reference when not wanted" in {
        navigator.nextPage(RequestAuthorisationPayeRefNeededPage, NormalMode, paye(noRef)) mustBe payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad()
      }
    }

    "nextPage in Check mode (through the Navigator)" - {

      "must go to Check your answers when everything is answered" in {
        payeJourney.pages.foreach { page =>
          navigator.nextPage(page, CheckMode, paye(testClient)) mustBe payeRoutes.RequestAuthorisationPayeCheckYourAnswersController.onPageLoad()
        }
      }

      "must go to the first page still to answer, in Check mode" in {
        navigator.nextPage(RequestAuthorisationPayeRefNeededPage, CheckMode, paye(testClient - "clientRef")) mustBe payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(CheckMode)
      }
    }

    "previousPage" - {

      "must go to AC3 from page 1 for a PAYE agent, who always has more than one service, and AC2 with only one" in {
        val payeAgent = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.PAYE -> "P", AgentService.CIS -> "P", AgentService.ERS -> "P"))
        val one       = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.PAYE -> "P"), activatedEnrolments = Seq(AgentEnrolment.PayeAgent))

        payeJourney.previousPage(RequestAuthorisationPayeEmpRefPage, NormalMode, paye(testClient), payeAgent) mustBe requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad()
        payeJourney.previousPage(RequestAuthorisationPayeEmpRefPage, NormalMode, paye(testClient), one) mustBe requestRoutes.RequestAuthorisationStartController.onPageLoad()
      }

      "must go to the page before" in {
        payeJourney.previousPage(RequestAuthorisationPayeRefNeededPage, NormalMode, paye(testClient), FakeIdentifierAction.agent) mustBe payeRoutes.RequestAuthorisationPayeAORefController.onPageLoad(NormalMode)
      }

      "must go to Check your answers in Check mode" in {
        payeJourney.previousPage(RequestAuthorisationPayeAORefPage, CheckMode, paye(testClient), FakeIdentifierAction.agent) mustBe payeJourney.checkYourAnswers
      }

      "must go to the last page asked from Check your answers" in {
        payeJourney.checkYourAnswersBack(paye(testClient)) mustBe payeRoutes.RequestAuthorisationPayeClientRefController.onPageLoad(NormalMode)
        payeJourney.checkYourAnswersBack(paye(noRef)) mustBe payeRoutes.RequestAuthorisationPayeRefNeededController.onPageLoad(NormalMode)
      }
    }

    "canOpen" - {

      "must always open page 1" in {
        payeJourney.canOpen(RequestAuthorisationPayeEmpRefPage, UserAnswers("id")) mustBe true
      }

      "must open a later page only when it is asked and every earlier page is answered" in {
        payeJourney.canOpen(RequestAuthorisationPayeAORefPage, paye(Json.obj("taxOffNo" -> "123", "employerRef" -> "AB12345"))) mustBe true
        payeJourney.canOpen(RequestAuthorisationPayeAORefPage, paye(Json.obj("taxOffNo" -> "123"))) mustBe false
        payeJourney.canOpen(RequestAuthorisationPayeClientRefPage, paye(noRef)) mustBe false
      }
    }

    "clientDetails" - {

      "must give the checked details for the test client" in {
        payeJourney.clientDetails(paye(testClient)) mustBe Right(PayeClientDetails("123", "AB12345", "123PA00123456", Some("Joe PAYE")))
      }

      "must keep a / in the tax office reference" in {
        payeJourney.clientDetails(paye(testClient + ("employerRef" -> JsString("AB/12")))).map(_.employerRef) mustBe Right("AB/12")
      }

      "must leave out a saved reference that is not asked" in {
        payeJourney.clientDetails(paye(noRef + ("clientRef" -> JsString("Joe PAYE")))).map(_.clientRef) mustBe Right(None)
      }

      "must go to page 1 when request.service is not PAYE" in {
        payeJourney.clientDetails(UserAnswers("id")) mustBe Left(payeJourney.firstPage)
      }
    }
  }
}
