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

package viewmodels

import models.responses.ApplicationCountsResponse
import play.api.i18n.Messages
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{Key, SummaryListRow, Value}

object SubmitClaimDeclarationSummary {

  def rows(
    refundingCountry: String,
    periodStart: String,
    periodEnd: String,
    counts: ApplicationCountsResponse
  )(implicit messages: Messages): Seq[SummaryListRow] = {
    val itemCount = counts.purchaseCount + counts.importCount
    val itemsText =
      if (itemCount == 1) messages("submitClaimDeclaration.item.singular")
      else messages("submitClaimDeclaration.item.plural", itemCount)
    val filesText = counts.attachmentCount match {
      case 0     => messages("submitClaimDeclaration.files.none")
      case 1     => messages("submitClaimDeclaration.files.singular")
      case count => messages("submitClaimDeclaration.files.plural", count)
    }

    Seq(
      row(messages("submitClaimDeclaration.summary.country"), refundingCountry),
      row(messages("submitClaimDeclaration.summary.start"), periodStart),
      row(messages("submitClaimDeclaration.summary.end"), periodEnd),
      row(messages("submitClaimDeclaration.summary.items"), itemsText),
      row(messages("submitClaimDeclaration.summary.documents"), filesText)
    )
  }

  private def row(keyText: String, valueText: String): SummaryListRow =
    SummaryListRow(
      key   = Key(content = Text(keyText), classes = "govuk-!-width-one-half"),
      value = Value(content = Text(valueText))
    )
}
