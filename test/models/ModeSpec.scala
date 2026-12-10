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

package models

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.mvc.QueryStringBindable

class ModeSpec extends AnyFreeSpec with Matchers {

  private val binder = implicitly[QueryStringBindable[Mode]]

  "Mode query string" - {

    "must bind mode=change as Check mode" in {
      binder.bind("mode", Map("mode" -> Seq("change"))) mustBe Some(Right(CheckMode))
    }

    "must not bind when there is no mode, so the route default (Normal mode) is used" in {
      binder.bind("mode", Map.empty) mustBe None
    }

    "must reject any other mode" in {
      binder.bind("mode", Map("mode" -> Seq("edit"))) mustBe Some(Left("Unknown mode edit"))
    }

    "must write Check mode as mode=change and Normal mode as nothing" in {
      binder.unbind("mode", CheckMode) mustBe "mode=change"
      binder.unbind("mode", NormalMode) mustBe ""
    }
  }
}
