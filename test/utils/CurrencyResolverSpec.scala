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

package utils

import base.SpecBase
import com.typesafe.config.ConfigFactory
import models.PurchaseImport
import pages.claim.RefundingCountryPage
import pages.purchase.RefundingCurrencyPage
import play.api.Configuration
import play.api.i18n.{Lang, Messages, MessagesImpl}
import play.api.test.Helpers.stubMessages

class CurrencyResolverSpec extends SpecBase {

  private val currencyConfig = Map(
    "DE" -> Seq(Currency("euro", "EUR", "€")),
    "EE" -> Seq(Currency("euro", "EUR", "€"), Currency("estonianKroon", "EEK", "kr"))
  )

  private val eurItem = PurchaseImport(
    itemNumber                  = 1,
    itemType                    = "P",
    goodsDescriptionCategory    = "1",
    goodsDescriptionSubCategory = Some("1.2"),
    currencyCode                = Some("EUR"),
    taxableAmount               = 333,
    vatAmount                   = 222,
    deductibleVatAmount         = 53
  )

  private val eekItem = eurItem.copy(itemNumber = 2, currencyCode = Some("EEK"))

  "CurrencyResolver.currencyNameAndPrefix" - {
    "must return selected currency name and symbol when present" in {
      val confString =
        """
          |currency.mapping = {
          |  BG = ["euro|EUR|€", "bulgarianLev|BGN|лв"]
          |}
        """.stripMargin

      implicit val messages: Messages = stubMessages()
      val cfg = Configuration(ConfigFactory.parseString(confString))
      val mapping = new CurrencyConfig(cfg)

      val ua = emptyUserAnswers
        .set(RefundingCountryPage, "BG")
        .success
        .value
        .set(RefundingCurrencyPage, "BGN")
        .success
        .value
      val (name, symbol) = CurrencyResolver.currencyNameAndPrefix(ua, mapping.currencyConfig)
      name.toLowerCase must include("bulgarian")
      symbol mustBe "лв"
    }

    "must fall back to default when nothing present" in {
      implicit val messages: Messages = stubMessages()
      val cfg = Configuration(ConfigFactory.parseString("currency.mapping = { }"))
      val mapping = new CurrencyConfig(cfg)
      val (name, symbol) = CurrencyResolver.currencyNameAndPrefix(emptyUserAnswers, mapping.currencyConfig)
      name mustBe "Euro"
      symbol mustBe "€"
    }
  }

  "CurrencyResolver.symbolForCode" - {

    "must return the symbol for a configured code" in {
      CurrencyResolver.symbolForCode("EUR", currencyConfig) mustBe "€"
      CurrencyResolver.symbolForCode("EEK", currencyConfig) mustBe "kr"
    }

    "must return an empty string for an unknown code" in {
      CurrencyResolver.symbolForCode("XXX", currencyConfig) mustBe ""
    }
  }

  "CurrencyResolver.symbolForTotal" - {

    "must return the symbol when all items share one currency" in {
      CurrencyResolver.symbolForTotal(List(eurItem, eurItem.copy(itemNumber = 2)), currencyConfig) mustBe "€"
    }

    "must use the currency code when only some items have one" in {
      CurrencyResolver.symbolForTotal(List(eurItem.copy(currencyCode = None), eurItem), currencyConfig) mustBe "€"
    }

    "must return an empty string when items use more than one currency" in {
      CurrencyResolver.symbolForTotal(List(eurItem, eekItem), currencyConfig) mustBe ""
    }

    "must return an empty string for an unknown currency code" in {
      CurrencyResolver.symbolForTotal(List(eurItem.copy(currencyCode = Some("XXX"))), currencyConfig) mustBe ""
    }

    "must return an empty string when there are no items" in {
      CurrencyResolver.symbolForTotal(List.empty, currencyConfig) mustBe ""
    }
  }
}
