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
import play.api.Logging
import play.api.i18n.Messages
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{SummaryListRow, Value}
import utils.Currency
import viewmodels.govuk.summarylist.*
import viewmodels.implicits.*

object ViewPurchaseImportListSummary extends Logging {

  def currencySymbol(list: List[PurchaseImport], currencyConfig: Map[String, Seq[Currency]]): String =
    list.flatMap(_.currencyCode).distinct match {
      case List(code) => symbolFor(code, currencyConfig)
      case _          => ""
    }

  def rows(list: List[PurchaseImport], currencyConfig: Map[String, Seq[Currency]])(implicit messages: Messages): Seq[SummaryListRow] =
    list.map { item =>
      val itemType = if (item.itemType == "P") "Purchase" else "Import"
      val category = PurchaseOrImportType.codeToType.getOrElse(item.goodsDescriptionCategory, "Unknown")
      val symbol = item.currencyCode.map(symbolFor(_, currencyConfig)).getOrElse("")
      val amount = symbol + amountFormat(item.deductibleVatAmount)

      SummaryListRowViewModel(
        key   = KeyViewModel(Text(s"$itemType ($category)")).withCssClass("govuk-!-width-one-half"),
        value = Value(content = Text(s"$amount VAT claim")),
        actions = Seq(
          ActionItemViewModel("site.view", "#") // TODO: RA9.2 / RA9.3 routes
            .withVisuallyHiddenText(messages("viewPurchasesImports.view.hidden", itemType.toLowerCase, category.toLowerCase, amount))
        )
      )
    }

  private def symbolFor(code: String, currencyConfig: Map[String, Seq[Currency]]): String =
    currencyConfig.values.flatten.find(_.code == code).map(_.symbol).getOrElse {
      logger.warn(s"No currency symbol configured for currency code: $code")
      ""
    }
}
