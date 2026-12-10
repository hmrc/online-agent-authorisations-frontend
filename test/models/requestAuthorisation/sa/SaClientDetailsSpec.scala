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

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers

class SaClientDetailsSpec extends AnyFreeSpec with Matchers {

  "knownFacts" - {

    "must match legacy for the test client" in {
      SaClientDetails("1897676568", "", abroad = false, Some("TF3 4ER"), Some("Joe SA")).knownFacts mustBe
        "UTR^1897676568|NINO^|POSTCODE^TF3 4ER|ABROADSIGNAL^N|"
    }

    "must send a blank postcode and Y when the client lives abroad" in {
      SaClientDetails("1897676568", "", abroad = true, None, None).knownFacts mustBe
        "UTR^1897676568|NINO^|POSTCODE^|ABROADSIGNAL^Y|"
    }

    "must include the NI number when given" in {
      SaClientDetails("1897676568", "QQ123456C", abroad = false, Some("TF3 4ER"), None).knownFacts mustBe
        "UTR^1897676568|NINO^QQ123456C|POSTCODE^TF3 4ER|ABROADSIGNAL^N|"
    }

    "must drop a leading 0 from the UTR, as legacy" in {
      SaClientDetails("0123456789", "", abroad = true, None, None).knownFacts must startWith("UTR^123456789|")
    }
  }
}
