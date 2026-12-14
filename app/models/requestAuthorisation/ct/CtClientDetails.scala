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

package models.requestAuthorisation.ct

/** The checked answers. `crn` or `postCode` is set depending on what the agent could give us; neither when the company is registered abroad. */
final case class CtClientDetails(
  ctr: String,
  crn: Option[String],
  postCode: Option[String],
  abroad: Boolean,
  clientRef: Option[String]
) {

  /**
   * As legacy: `UTR^{ctr}|CRN^{crn} or POSTCODE^{postCode}|AS^{Y or N}|ORGUNIT^0|`.
   * Only the chosen answer goes in. CT uses AS, not ABROADSIGNAL. The CT reference becomes a number, so a leading 0 is dropped.
   */
  def knownFacts: String = {
    val companyFact = crn.map(c => s"CRN^$c|").orElse(postCode.map(p => s"POSTCODE^$p|")).getOrElse("")

    s"UTR^${ctr.toLong}|${companyFact}AS^${if (abroad) "Y" else "N"}|ORGUNIT^0|"
  }
}
