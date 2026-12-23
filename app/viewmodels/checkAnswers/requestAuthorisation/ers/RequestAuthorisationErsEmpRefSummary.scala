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

package viewmodels.checkAnswers.requestAuthorisation.ers

import controllers.requestAuthorisation.ers.routes
import models.{CheckMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.ers.RequestAuthorisationErsEmpRefPage
import play.api.i18n.Messages
import play.twirl.api.HtmlFormat
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.SummaryListRow
import viewmodels.govuk.summarylist.*
import viewmodels.implicits.*

object RequestAuthorisationErsEmpRefSummary  {

  def row(answers: UserAnswers)(implicit messages: Messages): Option[SummaryListRow] =
    RequestAuthorisationErsEmpRefPage.get(answers).map {
      answer =>

        SummaryListRowViewModel(
          key     = "requestAuthorisationErsEmpRef.checkYourAnswersLabel",
          value   = ValueViewModel(HtmlFormat.escape(answer).toString),
          actions = Seq(
            ActionItemViewModel("site.change", routes.RequestAuthorisationErsEmpRefController.onPageLoad(CheckMode).url)
              .withVisuallyHiddenText(messages("requestAuthorisationErsEmpRef.change.hidden"))
              .withAttribute("id" -> "change-empref")
          )
        )
    }
}
