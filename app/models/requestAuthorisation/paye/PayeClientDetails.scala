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

package models.requestAuthorisation.paye

final case class PayeClientDetails(
  taxOffNo: String,
  employerRef: String,
  acctOffRef: String,
  clientRef: Option[String]
) {

  /** The employer PAYE reference as the agent typed it, for example 123/AB12345. */
  def employerPayeReference: String = s"$taxOffNo/$employerRef"

  /** As legacy: `TAXOFFICE^{taxOffNo}|EMPREF^{employerRef}|AOREF^{acctOffRef}|`. */
  def knownFacts: String =
    s"TAXOFFICE^$taxOffNo|EMPREF^$employerRef|AOREF^$acctOffRef|"
}
