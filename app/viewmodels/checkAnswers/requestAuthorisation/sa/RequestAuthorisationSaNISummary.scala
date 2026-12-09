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

package viewmodels.checkAnswers.requestAuthorisation.sa

import controllers.requestAuthorisation.sa.routes
import models.{CheckMode, UserAnswers}
import pages.*
import pages.requestAuthorisation.sa.{RequestAuthorisationSaNINeededPage, RequestAuthorisationSaNIPage}
import play.api.i18n.Messages
import play.twirl.api.HtmlFormat
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.SummaryListRow
import viewmodels.govuk.summarylist.*
import viewmodels.implicits.*

object RequestAuthorisationSaNISummary  {

  def row(answers: UserAnswers)(implicit messages: Messages): Option[SummaryListRow] =
    answers.get(RequestAuthorisationSaNIPage).filter(_ => answers.get(RequestAuthorisationSaNINeededPage).contains(true)).map {
      answer =>

        SummaryListRowViewModel(
          key     = "requestAuthorisationSaNI.checkYourAnswersLabel",
          value   = ValueViewModel(HtmlFormat.escape(answer).toString),
          actions = Seq(
            ActionItemViewModel("site.change", routes.RequestAuthorisationSaNIController.onPageLoad(CheckMode).url)
              .withVisuallyHiddenText(messages("requestAuthorisationSaNI.change.hidden"))
              .withAttribute("id" -> "change-ni")
          )
        )
    }
}
