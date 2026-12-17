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

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers

class PayeClientDetailsSpec extends AnyFreeSpec with Matchers {

  private val details = PayeClientDetails("123", "AB12345", "123PA00123456", Some("Joe PAYE"))

  "knownFacts" - {

    "must match legacy for the test client" in {
      details.knownFacts mustBe "TAXOFFICE^123|EMPREF^AB12345|AOREF^123PA00123456|"
    }
  }

  "employerPayeReference" - {

    "must join the two parts with a /" in {
      details.employerPayeReference mustBe "123/AB12345"
    }
  }
}
