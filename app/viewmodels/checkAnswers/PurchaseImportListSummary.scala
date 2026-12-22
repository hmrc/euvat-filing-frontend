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

package viewmodels.checkAnswers

import config.AmountFormatter.amountFormat
import models.requests.DataRequest
import models.{AmendMode, Mode, NormalMode, PurchaseImport, PurchaseOrImportType, UserAnswers}
import queries.ClaimApplicationResponseQuery
import controllers.purchase.routes as purchaseRoutes
import controllers.imports.routes as importsRoutes
import play.api.i18n.Messages
import play.twirl.api.Html
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.{HtmlContent, Text}
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{SummaryListRow, Value}
import utils.{Currency, CurrencyResolver}
import viewmodels.govuk.summarylist.*
import viewmodels.implicits.*
import controllers.routes

object PurchaseImportListSummary {

  def rows(userAnswers: UserAnswers, list: List[PurchaseImport], config: Map[String, Seq[Currency]], mode: Mode = NormalMode)(implicit
                                                                                                                              messages: Messages,
                                                                                                                              request: DataRequest[?]
  ): Seq[SummaryListRow] = {
    val (completeClaims, incompleteClaims) = list.partition(_.deductibleVatAmount > 0) // split between incomplete and complete items
    (incompleteClaims ++ completeClaims) // display incomplete first and the completed ones
      .map { item =>
        val itemNumber = item.itemNumber
        val vatClaim = item.deductibleVatAmount
        val category = PurchaseOrImportType.codeToType.getOrElse(item.goodsDescriptionCategory, "Unknown")
        val itemTypeCode = item.itemType

        val itemType = if (item.itemType == "P") { "Purchase" }
        else { "Import" }

        val maybeAppId = userAnswers.get(ClaimApplicationResponseQuery).map(_.applicationId)

        val changeOrAddDetailsHref = maybeAppId match
          case Some(appId) if vatClaim == 0 && item.itemType == "P" => purchaseRoutes.PurchaseTypeController.addDetails(appId, itemNumber).url
          case Some(appId) if vatClaim == 0 && item.itemType == "I" => importsRoutes.ImportTypeController.addDetails(appId, itemNumber).url
          case Some(appId) if item.itemType == "P" => purchaseRoutes.CheckYourPurchaseDetailsController.changeYourAnswers(appId, itemNumber).url
          case Some(appId) if item.itemType == "I" => importsRoutes.CheckYourImportDetailsController.changeYourAnswers(appId, itemNumber).url
          case _                                   => routes.JourneyRecoveryController.onPageLoad().url

        val currencySymbol =
          if (vatClaim == 0) "" else item.currencyCode.map(CurrencyResolver.symbolForCode(_, config)).getOrElse("")

        displaySummaryListRow(itemNumber, itemType, itemTypeCode, category, currencySymbol, vatClaim, changeOrAddDetailsHref, mode)
      }
  }

  private def displaySummaryListRow(itemNumber: Int,
                                    itemType: String,
                                    itemTypeCode: String,
                                    category: String,
                                    currencySymbol: String = "",
                                    vatClaim: BigDecimal = 0,
                                    changeOrAddDetailsHref: String,
                                    mode: Mode
                                   )(implicit
    messages: Messages
  ): SummaryListRow = {
    val removeUrl = routes.RemoveItemController.onPageLoad(itemTypeCode, itemNumber).url
    val canRemove = mode != AmendMode
    SummaryListRowViewModel(
      key = KeyViewModel(itemType + " (" + category + ")").withCssClass("govuk-!-width-one-half"),
      value = if (vatClaim == 0) {
        Value(content = HtmlContent(Html("<strong class='govuk-tag'>Incomplete</strong>")))
      } else {
        Value(content = Text(s"$currencySymbol" + amountFormat(vatClaim) + " VAT claim"))
      },
      actions = if (vatClaim == 0) {
        Seq(
          Some(ActionItemViewModel("site.add", changeOrAddDetailsHref).withVisuallyHiddenText(
            messages("purchaseImportSummary.incomplete.add.hidden", itemType, category)
          )),
          Option.when(canRemove)(ActionItemViewModel("site.remove", removeUrl).withVisuallyHiddenText(
            messages("purchaseImportSummary.incomplete.remove.hidden", itemType, category)
          ))
        ).flatten
      } else {
        Seq(
          Some(ActionItemViewModel("site.change", changeOrAddDetailsHref).withVisuallyHiddenText(
            messages("purchaseImportSummary.complete.change.hidden", itemType, category, currencySymbol + amountFormat(vatClaim))
          )),
          Option.when(canRemove)(ActionItemViewModel("site.remove", removeUrl).withVisuallyHiddenText(
            messages("purchaseImportSummary.complete.remove.hidden", itemType, category, currencySymbol + amountFormat(vatClaim))
          ))
        ).flatten
      }
    )
  }

}
