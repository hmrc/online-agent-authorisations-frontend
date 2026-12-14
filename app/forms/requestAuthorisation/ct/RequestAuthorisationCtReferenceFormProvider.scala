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

package forms.requestAuthorisation.ct

import forms.mappings.Mappings
import play.api.data.Form

import javax.inject.Inject

/** 10 digits. Spaces are removed, so "97541 00183" is accepted and saved as "9754100183". */
class RequestAuthorisationCtReferenceFormProvider @Inject() extends Mappings {

  def apply(): Form[String] =
    Form(
      "value" -> text("requestAuthorisationCtReference.error.required")
        .transform[String](_.replaceAll("\\s", ""), identity)
        .verifying(regexp("""^\d{10}$""", "requestAuthorisationCtReference.error.format"))
    )
}
