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

package controllers.agentAuthorisation

import models.AgentService


/**
 * URLs of OAA pages that don't have a controller yet.
 * TODO: swap each one for its reverse route once the page exists.
 */
object OaaUrls {

  private def authorisations: String = controllers.routes.AuthorisationsController.onPageLoad().url

  private def requestAuthorisation: String = controllers.requestAuthorisation.routes.RequestAuthorisationStartController.onPageLoad().url

  def clientDetails(service: AgentService): String = service match {
    case AgentService.SA   => controllers.requestAuthorisation.sa.routes.RequestAuthorisationSaUTRController.onPageLoad(models.NormalMode).url
    case AgentService.CT   => controllers.requestAuthorisation.ct.routes.RequestAuthorisationCtReferenceController.onPageLoad(models.NormalMode).url
    case AgentService.PAYE => controllers.requestAuthorisation.paye.routes.RequestAuthorisationPayeEmpRefController.onPageLoad(models.NormalMode).url
    case AgentService.CIS  => controllers.requestAuthorisation.cis.routes.RequestAuthorisationCisEmpRefController.onPageLoad(models.NormalMode).url
    case AgentService.ERS  => controllers.requestAuthorisation.ers.routes.RequestAuthorisationErsEmpRefController.onPageLoad(models.NormalMode).url
    case other             => s"$requestAuthorisation/${clientDetailsSlugs(other)}/client-details"
  }

  val clientDetailsSlugs: Map[AgentService, String] = Map(
    AgentService.SA     -> "self-assessment",
    AgentService.CT     -> "corporation-tax",
    AgentService.PAYE   -> "paye",
    AgentService.CIS    -> "construction-industry-scheme",
    AgentService.ERS    -> "employment-related-securities",
    AgentService.EUVAT  -> "vat-eu-refunds",
    AgentService.NOVA   -> "notification-of-vehicle-arrivals",
    AgentService.MOSS   -> "moss-union",
    AgentService.MOSSNU -> "moss-non-union",
    AgentService.MGD    -> "machine-games-duty"
  )

  /** AC5 Already requested (duplicate request) */
  def alreadyRequested: String = s"$requestAuthorisation/already-requested"

  /** AC8 Maximum requests reached */
  def limitReached: String = s"$requestAuthorisation/limit-reached"

  /** AC6 Unsubmitted requests */
  def unsubmittedRequests: String = s"$authorisations/unsubmitted-requests"

  /** AC13 Enter authorisation code */
  def pendingRequests: String = s"$authorisations/pending-requests"

  /** YA2 Change your details */
  def changeDetails: String = s"$authorisations/your-account/change-details"

  /** YA5 Change your password */
  def changePassword: String = s"$authorisations/your-account/change-password"
}
