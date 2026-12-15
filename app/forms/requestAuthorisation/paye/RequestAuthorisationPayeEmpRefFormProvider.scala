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

import forms.mappings.Mappings
import play.api.data.Form

import javax.inject.Inject

/** 3 digits, a /, then 1 to 10 of letters, digits and . / ( ) ' & , - . Spaces are removed and case is kept, so "123/ab 12345" is saved as "123/ab12345". */
class RequestAuthorisationPayeEmpRefFormProvider @Inject() extends Mappings {

  def apply(): Form[String] =
    Form(
      "value" -> text("requestAuthorisationPayeEmpRef.error.required")
        .transform[String](_.replaceAll("\\s", ""), identity)
        .verifying(regexp("""^\d{3}/[A-Za-z0-9./()'&,\-]{1,10}$""", "requestAuthorisationPayeEmpRef.error.format"))
    )
}
