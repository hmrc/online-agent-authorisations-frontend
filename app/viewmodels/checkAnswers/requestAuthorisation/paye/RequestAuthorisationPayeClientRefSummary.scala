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

package viewmodels.checkAnswers.requestAuthorisation.paye

import controllers.requestAuthorisation.paye.routes
import models.{CheckMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.paye.{RequestAuthorisationPayeClientRefPage, RequestAuthorisationPayeRefNeededPage}
import play.api.i18n.Messages
import play.twirl.api.HtmlFormat
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.SummaryListRow
import viewmodels.govuk.summarylist.*
import viewmodels.implicits.*

object RequestAuthorisationPayeClientRefSummary  {

  def row(answers: UserAnswers)(implicit messages: Messages): Option[SummaryListRow] =
    answers.get(RequestAuthorisationPayeClientRefPage).filter(_ => answers.get(RequestAuthorisationPayeRefNeededPage).contains(true)).map {
      answer =>

        SummaryListRowViewModel(
          key     = "requestAuthorisationPayeClientRef.checkYourAnswersLabel",
          value   = ValueViewModel(HtmlFormat.escape(answer).toString),
          actions = Seq(
            ActionItemViewModel("site.change", routes.RequestAuthorisationPayeClientRefController.onPageLoad(CheckMode).url)
              .withVisuallyHiddenText(messages("requestAuthorisationPayeClientRef.change.hidden"))
              .withAttribute("id" -> "change-clientref")
          )
        )
    }
}
