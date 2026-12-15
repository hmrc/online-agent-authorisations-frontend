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

package pages.requestAuthorisation.paye

import models.UserAnswers
import pages.{Page, QuestionPage, RequestClientDetailsPage}
import play.api.libs.json.JsPath

import scala.util.Try

/** Tax office number, the part of the employer PAYE reference before the first / (`request.clientDetails.taxOffNo`). */
case object RequestAuthorisationPayeTaxOffNoPage extends QuestionPage[String] {

  override def path: JsPath = RequestClientDetailsPage.path \ toString

  override def toString: String = "taxOffNo"
}

/** Tax office reference, the part of the employer PAYE reference after the first / (`request.clientDetails.employerRef`). */
case object RequestAuthorisationPayeEmployerRefPage extends QuestionPage[String] {

  override def path: JsPath = RequestClientDetailsPage.path \ toString

  override def toString: String = "employerRef"
}

/**
 * The employer PAYE reference page. It asks for the reference in one box, but saves it as the two legacy parts,
 * taxOffNo and employerRef, split on the first /, so the known facts are unchanged.
 */
case object RequestAuthorisationPayeEmpRefPage extends Page {

  override def toString: String = "empRef"

  /** The saved reference as typed into the box, for example 123/AB12345. */
  def get(answers: UserAnswers): Option[String] =
    for {
      taxOffNo    <- answers.get(RequestAuthorisationPayeTaxOffNoPage)
      employerRef <- answers.get(RequestAuthorisationPayeEmployerRefPage)
    } yield s"$taxOffNo/$employerRef"

  /** Saves a checked reference (it always has a /) as its two parts. */
  def set(answers: UserAnswers, value: String): Try[UserAnswers] = {
    val (taxOffNo, employerRef) = value.span(_ != '/')
    answers.set(RequestAuthorisationPayeTaxOffNoPage, taxOffNo).flatMap(_.set(RequestAuthorisationPayeEmployerRefPage, employerRef.drop(1)))
  }
}
