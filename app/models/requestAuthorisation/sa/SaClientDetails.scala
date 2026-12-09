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

package models.requestAuthorisation.sa

final case class SaClientDetails(
  utr: String,
  nino: String,
  abroad: Boolean,
  postCode: Option[String],
  clientRef: Option[String]
) {

  /**
   * As legacy: `UTR^{utr}|NINO^{nino}|POSTCODE^{postCode}|ABROADSIGNAL^{Y or N}|`.
   * NINO and POSTCODE are always present, blank if not given (NINO is blank when the agent does not know it). The UTR becomes a number, so a leading 0 is dropped.
   */
  def knownFacts: String =
    s"UTR^${utr.toLong}|NINO^$nino|POSTCODE^${postCode.getOrElse("")}|ABROADSIGNAL^${if (abroad) "Y" else "N"}|"
}
