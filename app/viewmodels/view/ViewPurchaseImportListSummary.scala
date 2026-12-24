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

package viewmodels.view

import config.AmountFormatter.amountFormat
import models.{PurchaseImport, PurchaseOrImportType}
import play.api.i18n.Messages
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{SummaryListRow, Value}
import utils.{Currency, CurrencyResolver}
import viewmodels.govuk.summarylist.*
import viewmodels.implicits.*

object ViewPurchaseImportListSummary {

  def rows(list: List[PurchaseImport], currencyConfig: Map[String, Seq[Currency]])(implicit messages: Messages): Seq[SummaryListRow] =
    list.map { item =>
      val itemType = if (item.itemType == "P") "Purchase" else "Import"
      val category = PurchaseOrImportType.codeToType.getOrElse(item.goodsDescriptionCategory, "Unknown")
      val symbol = item.currencyCode.map(CurrencyResolver.symbolForCode(_, currencyConfig)).getOrElse("")
      val amount = symbol + amountFormat(item.deductibleVatAmount)

      SummaryListRowViewModel(
        key   = KeyViewModel(Text(s"$itemType ($category)")).withCssClass("govuk-!-width-one-half"),
        value = Value(content = Text(s"$amount VAT claim")),
        actions = if (item.itemType == "P") {
          Seq(
            ActionItemViewModel("site.view",
                                controllers.view.routes.SupportingDocumentsController.onPageLoad(item.itemNumber).url
                               ) // TODO: RA9.2 / RA9.3 routes - Purchase link
              .withVisuallyHiddenText(messages("viewPurchasesImports.view.hidden", itemType.toLowerCase, category.toLowerCase, amount))
          )
        } else {
          Seq(
            ActionItemViewModel("site.view",
                                controllers.view.routes.SupportingDocumentsController.onPageLoad(item.itemNumber).url
                               ) // TODO: RA9.2 / RA9.3 routes - Import link
              .withVisuallyHiddenText(messages("viewPurchasesImports.view.hidden", itemType.toLowerCase, category.toLowerCase, amount))
          )
        }
      )
    }
}
