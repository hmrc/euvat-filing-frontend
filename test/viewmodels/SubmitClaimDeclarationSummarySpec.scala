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

import base.SpecBase
import models.responses.ApplicationCountsResponse
import play.twirl.api.Html

class SubmitClaimDeclarationSummarySpec extends SpecBase {

  private val application = applicationBuilder().build()

  private def text(html: Html): String = html.body

  "SubmitClaimDeclarationSummary" - {
    "builds the rows in the expected order with one-half key widths" in {
      val rows = SubmitClaimDeclarationSummary.rows(
        "Austria",
        "September 2025",
        "December 2025",
        ApplicationCountsResponse(purchaseCount = 1, importCount = 0, attachmentCount = 0)
      )(messages(application))

      rows.map(row => text(row.key.content.asHtml)) mustBe Seq(
        "Refunding country",
        "Refund period start date",
        "Refund period end date",
        "Purchases and imports",
        "Supporting documents"
      )
      rows.map(row => text(row.value.content.asHtml)) mustBe Seq(
        "Austria",
        "September 2025",
        "December 2025",
        "1 item added to claim",
        "No files uploaded to claim"
      )
      rows.foreach(_.key.classes must include("govuk-!-width-one-half"))
    }

    "uses plural wording for combined purchase and import counts and attachments" in {
      val rows = SubmitClaimDeclarationSummary.rows(
        "Austria",
        "September 2025",
        "December 2025",
        ApplicationCountsResponse(purchaseCount = 3, importCount = 2, attachmentCount = 4)
      )(messages(application))

      text(rows(3).value.content.asHtml) mustBe "5 items added to claim"
      text(rows(4).value.content.asHtml) mustBe "4 files uploaded to claim"
    }

    "uses singular wording for one uploaded file" in {
      val rows = SubmitClaimDeclarationSummary.rows(
        "Austria",
        "September 2025",
        "December 2025",
        ApplicationCountsResponse(purchaseCount = 0, importCount = 4, attachmentCount = 1)
      )(messages(application))

      text(rows(3).value.content.asHtml) mustBe "4 items added to claim"
      text(rows(4).value.content.asHtml) mustBe "1 file uploaded to claim"
    }
  }
}
