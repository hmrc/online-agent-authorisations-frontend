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
import controllers.requestAuthorisation.ct.routes as ctRoutes
import controllers.requestAuthorisation.routes as requestRoutes
import models.requestAuthorisation.ct.CtClientDetails
import models.{AgentEnrolment, AgentService, CheckMode, NormalMode, UserAnswers}
import pages.Page
import pages.requestAuthorisation.ct.*
import play.api.libs.json.{JsBoolean, JsObject, JsString, Json}

class CtJourneySpec extends SpecBase {

  private val testClient = Json.obj("ctr" -> "9754100183", "ctKnownFact" -> "postCode", "postCode" -> "TF3 4ER", "refNeeded" -> true, "clientRef" -> "Joe CT")
  private val withCrn    = testClient - "postCode" + ("ctKnownFact" -> JsString("crn")) + ("crn" -> JsString("54100183"))
  private val abroad     = Json.obj("ctr" -> "9754100183", "ctKnownFact" -> "abroad", "refNeeded" -> false)

  private def ct(details: JsObject): UserAnswers =
    UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "CT", "clientDetails" -> details)))

  private val ctJourney = TestCtJourney()
  private val navigator = new Navigator(TestSaJourney(), ctJourney, TestPayeJourney(), TestCisJourney(), TestErsJourney())

  private def journeyFrom(details: JsObject): Seq[String] =
    Iterator.iterate(Option[Page](RequestAuthorisationCtReferencePage)) { page =>
      val next = navigator.nextPage(page.value, NormalMode, ct(details))
      ctJourney.pages.find(p => ctJourney.pageUrl(p, NormalMode) == next)
    }.takeWhile(_.isDefined).map(_.value.toString).toSeq

  "CtJourney" - {

    "start" - {

      "must keep the answers when the service is already CT" in {
        val answers = ct(testClient)
        ctJourney.start(answers) mustBe answers
      }

      "must set request.service CT and drop another service's client details" in {
        val sa = UserAnswers("id", Json.obj("request" -> Json.obj("service" -> "SA", "clientDetails" -> Json.obj("utr" -> "1"))))
        ctJourney.start(sa).data mustBe Json.obj("request" -> Json.obj("service" -> "CT"))
      }
    }

    "nextPage in Normal mode (through the Navigator)" - {

      "must ask only for what the agent can give us" in {
        journeyFrom(testClient) mustBe Seq("ctr", "ctKnownFact", "postCode", "refNeeded", "clientRef")
        journeyFrom(withCrn) mustBe Seq("ctr", "ctKnownFact", "crn", "refNeeded", "clientRef")
        journeyFrom(abroad) mustBe Seq("ctr", "ctKnownFact", "refNeeded")
      }

      "must end at Check your answers" in {
        navigator.nextPage(RequestAuthorisationCtClientRefPage, NormalMode, ct(testClient)) mustBe ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad()
        navigator.nextPage(RequestAuthorisationCtRefNeededPage, NormalMode, ct(abroad)) mustBe ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad()
      }
    }

    "nextPage in Check mode (through the Navigator)" - {

      "must go to Check your answers when everything is answered" in {
        ctJourney.pages.foreach { page =>
          navigator.nextPage(page, CheckMode, ct(testClient)) mustBe ctRoutes.RequestAuthorisationCtCheckYourAnswersController.onPageLoad()
        }
      }

      "must go to the first page still to answer, in Check mode" in {
        navigator.nextPage(RequestAuthorisationCtCompanyDetailsPage, CheckMode, ct(withCrn - "crn")) mustBe ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(CheckMode)
      }
    }

    "previousPage" - {

      "must go to AC2 from page 1 when the agent has one service, and AC3 when more" in {
        val one  = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.CT -> "C"), activatedEnrolments = Seq(AgentEnrolment.CtAgent))
        val many = FakeIdentifierAction.agent.copy(agentReferences = Map(AgentService.SA -> "S", AgentService.CT -> "C"))

        ctJourney.previousPage(RequestAuthorisationCtReferencePage, NormalMode, ct(testClient), one) mustBe requestRoutes.RequestAuthorisationStartController.onPageLoad()
        ctJourney.previousPage(RequestAuthorisationCtReferencePage, NormalMode, ct(testClient), many) mustBe requestRoutes.RequestAuthorisationServiceSelectController.onPageLoad()
      }

      "must go to the page before, skipping those not asked" in {
        ctJourney.previousPage(RequestAuthorisationCtRefNeededPage, NormalMode, ct(abroad), FakeIdentifierAction.agent) mustBe ctRoutes.RequestAuthorisationCtCompanyDetailsController.onPageLoad(NormalMode)
        ctJourney.previousPage(RequestAuthorisationCtRefNeededPage, NormalMode, ct(withCrn), FakeIdentifierAction.agent) mustBe ctRoutes.RequestAuthorisationCtCRNController.onPageLoad(NormalMode)
      }

      "must go to Check your answers in Check mode" in {
        ctJourney.previousPage(RequestAuthorisationCtCRNPage, CheckMode, ct(withCrn), FakeIdentifierAction.agent) mustBe ctJourney.checkYourAnswers
      }

      "must go to the last page asked from Check your answers" in {
        ctJourney.checkYourAnswersBack(ct(testClient)) mustBe ctRoutes.RequestAuthorisationCtClientRefController.onPageLoad(NormalMode)
      }
    }

    "canOpen" - {

      "must always open page 1" in {
        ctJourney.canOpen(RequestAuthorisationCtReferencePage, UserAnswers("id")) mustBe true
      }

      "must open a later page only when it is asked and every earlier page is answered" in {
        ctJourney.canOpen(RequestAuthorisationCtRefNeededPage, ct(testClient - "clientRef")) mustBe true
        ctJourney.canOpen(RequestAuthorisationCtRefNeededPage, ct(testClient - "postCode")) mustBe false
        ctJourney.canOpen(RequestAuthorisationCtCRNPage, ct(testClient)) mustBe false
        ctJourney.canOpen(RequestAuthorisationCtPostcodePage, ct(withCrn)) mustBe false
      }
    }

    "clientDetails" - {

      "must give the checked details for each answer to Which of these can you give us?" in {
        ctJourney.clientDetails(ct(testClient)) mustBe Right(CtClientDetails("9754100183", None, Some("TF3 4ER"), abroad = false, Some("Joe CT")))
        ctJourney.clientDetails(ct(withCrn)) mustBe Right(CtClientDetails("9754100183", Some("54100183"), None, abroad = false, Some("Joe CT")))
        ctJourney.clientDetails(ct(abroad)) mustBe Right(CtClientDetails("9754100183", None, None, abroad = true, None))
      }

      "must leave out a saved number, postcode or reference that is not asked" in {
        val details = withCrn ++ Json.obj("ctKnownFact" -> "abroad", "postCode" -> "TF3 4ER", "refNeeded" -> JsBoolean(false))
        ctJourney.clientDetails(ct(details)) mustBe Right(CtClientDetails("9754100183", None, None, abroad = true, None))
      }

      "must go to page 1 when request.service is not CT" in {
        ctJourney.clientDetails(UserAnswers("id")) mustBe Left(ctJourney.firstPage)
      }
    }
  }
}
