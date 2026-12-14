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

import models.Enumerable
import play.api.libs.json.{Format, JsError, JsString, JsSuccess, Reads, Writes}

/** What the agent can give us to identify the company (`request.clientDetails.ctKnownFact`). */
enum CtKnownFact(val code: String):
  case Crn      extends CtKnownFact("crn")
  case Postcode extends CtKnownFact("postCode")
  case Abroad   extends CtKnownFact("abroad")

  override def toString: String = code

object CtKnownFact:

  implicit val enumerable: Enumerable[CtKnownFact] =
    Enumerable(CtKnownFact.values.toSeq.map(fact => fact.code -> fact)*)

  implicit val format: Format[CtKnownFact] = Format(
    Reads.StringReads.flatMap(code => Reads(_ => enumerable.withName(code).fold(JsError(s"Unknown CT known fact $code"))(JsSuccess(_)))),
    Writes(fact => JsString(fact.code))
  )
