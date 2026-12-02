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


/**
 * URLs of OAA pages that don't have a controller yet.
 * TODO: swap each one for its reverse route once the page exists.
 */
object OaaUrls {

  private def authorisations: String = controllers.routes.AuthorisationsController.onPageLoad().url

  private def requestAuthorisation: String = controllers.agentAuthorisation.routes.RequestAuthorisationStartController.onPageLoad().url

  /** AC3 Select service: sends a one-service agent straight on, otherwise shows the service checkboxes */
  def selectService: String = s"$requestAuthorisation/select-service"

  /** AC6 Unsubmitted requests */
  def unsubmittedRequests: String = s"$authorisations/unsubmitted-requests"

  /** AC13 Enter authorisation code */
  def pendingRequests: String = s"$authorisations/pending-requests"

  /** YA2 Change your details */
  def changeDetails: String = s"$authorisations/your-account/change-details"

  /** YA5 Change your password */
  def changePassword: String = s"$authorisations/your-account/change-password"
}
