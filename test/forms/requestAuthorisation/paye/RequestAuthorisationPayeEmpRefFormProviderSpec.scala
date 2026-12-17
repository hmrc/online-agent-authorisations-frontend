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

package forms.requestAuthorisation.paye

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.data.FormError

class RequestAuthorisationPayeEmpRefFormProviderSpec extends AnyFreeSpec with Matchers {

  private val form = new RequestAuthorisationPayeEmpRefFormProvider()()

  private def bind(value: Option[String]) = form.bind(value.map("value" -> _).toMap)

  ".value" - {

    Seq(
      "123/AB12345"         -> "123/AB12345",
      " 123 / ab 12345 "    -> "123/ab12345",
      "123/AB/1"            -> "123/AB/1",
      "123/A.B()'&,-/"      -> "123/A.B()'&,-/",
      "123/1234567890"      -> "123/1234567890"
    ).foreach { case (posted, saved) =>
      s"must bind '$posted' as '$saved'" in {
        bind(Some(posted)).value mustBe Some(saved)
      }
    }

    Seq(
      None                -> "requestAuthorisationPayeEmpRef.error.required",
      Some("")            -> "requestAuthorisationPayeEmpRef.error.required",
      Some("   ")         -> "requestAuthorisationPayeEmpRef.error.required",
      Some("12/AB12345")   -> "requestAuthorisationPayeEmpRef.error.format",
      Some("123/12345678901")-> "requestAuthorisationPayeEmpRef.error.format",
      Some("189767656A")  -> "requestAuthorisationPayeEmpRef.error.format"
    ).foreach { case (posted, key) =>
      s"must give $key for ${posted.fold("nothing")(p => s"'$p'")}" in {
        bind(posted).errors.map(e => FormError(e.key, e.message)) mustBe Seq(FormError("value", key))
      }
    }

    "must fill with the saved value" in {
      form.fill("abc")("value").value mustBe Some("abc")
    }
  }
}
