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

import base.SpecBase
import models.PurchaseImport
import play.api.i18n.Messages
import utils.Currency
import viewmodels.ViewPurchaseImportListSummary

class ViewPurchaseImportListSummarySpec extends SpecBase {

  private val application = applicationBuilder().build()
  private implicit val msgs: Messages = messages(application)

  private val currencyConfig = Map(
    "DE" -> Seq(Currency("euro", "EUR", "€")),
    "EE" -> Seq(Currency("euro", "EUR", "€"), Currency("estonianKroon", "EEK", "kr"))
  )

  private val purchase = PurchaseImport(
    itemNumber                  = 1,
    itemType                    = "P",
    goodsDescriptionCategory    = "1",
    goodsDescriptionSubCategory = Some("1.2"),
    currencyCode                = Some("EUR"),
    taxableAmount               = 333,
    vatAmount                   = 222,
    deductibleVatAmount         = 53
  )

  private val anImport = purchase.copy(itemNumber = 2, itemType = "I")
  private val eekImport = purchase.copy(itemNumber = 2, itemType = "I", currencyCode = Some("EEK"))

  "currencySymbol" - {

    "returns the symbol for the items' currency code" in {
      ViewPurchaseImportListSummary.currencySymbol(List(purchase), currencyConfig) mustBe "€"
    }

    "uses the currency code when only some items have one" in {
      val list = List(purchase.copy(currencyCode = None), purchase)
      ViewPurchaseImportListSummary.currencySymbol(list, currencyConfig) mustBe "€"
    }

    "returns an empty string when items use more than one currency" in {
      ViewPurchaseImportListSummary.currencySymbol(List(purchase, eekImport), currencyConfig) mustBe ""
    }

    "returns an empty string for an unknown currency code" in {
      ViewPurchaseImportListSummary.currencySymbol(List(purchase.copy(currencyCode = Some("XXX"))), currencyConfig) mustBe ""
    }

    "returns an empty string when there are no items" in {
      ViewPurchaseImportListSummary.currencySymbol(List.empty, currencyConfig) mustBe ""
    }
  }

  "rows" - {

    "builds a row for a purchase with key, value, half-width key and a View action" in {
      val row = ViewPurchaseImportListSummary.rows(List(purchase), currencyConfig).head

      row.key.content.asHtml.body mustBe "Purchase (Fuel)"
      row.key.classes must include("govuk-!-width-one-half")
      row.value.content.asHtml.body mustBe "€53.00 VAT claim"

      val action = row.actions.value.items.head
      action.content.asHtml.body must include("View")
      action.visuallyHiddenText.value mustBe "purchase for fuel with a VAT claim of €53.00"
    }

    "labels imports as Import" in {
      val row = ViewPurchaseImportListSummary.rows(List(anImport), currencyConfig).head
      row.key.content.asHtml.body mustBe "Import (Fuel)"
    }

    "shows each item's own currency symbol" in {
      val rows = ViewPurchaseImportListSummary.rows(List(purchase, eekImport), currencyConfig)

      rows.head.value.content.asHtml.body mustBe "€53.00 VAT claim"
      rows(1).value.content.asHtml.body mustBe "kr53.00 VAT claim"
      rows(1).actions.value.items.head.visuallyHiddenText.value mustBe "import for fuel with a VAT claim of kr53.00"
    }

    "has exactly one action (View) per row and no Change or Remove" in {
      ViewPurchaseImportListSummary.rows(List(purchase, anImport), currencyConfig).foreach { row =>
        row.actions.value.items must have size 1
      }
    }

    "returns no rows for an empty list" in {
      ViewPurchaseImportListSummary.rows(List.empty, currencyConfig) mustBe empty
    }
  }
}
