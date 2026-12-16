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

import models.{PurchaseImport, UserAnswers}
import pages.imports.ImportCurrencyPage
import pages.purchase.RefundingCurrencyPage
import play.api.Logging
import play.api.i18n.Messages

object CurrencyResolver extends Logging {

  /** Return (currencyName, currencySymbol) for the user's selected or default currency for the refunding country. Falls back to ("", "€") when
    * nothing is available.
    */
  def currencyNameAndPrefix(userAnswers: UserAnswers, config: Map[String, Seq[Currency]])(implicit messages: Messages): (String, String) = {
    val default = ("Euro", "€")
    def humanizeName(name: String): String =
      name
        .replaceAll("([a-z])([A-Z])", "$1 $2")
        .split("[ _-]+")
        .filter(_.nonEmpty)
        .map(s => s.head.toUpper.toString + s.tail)
        .mkString(" ")

    CountryCode
      .findCountryCode(userAnswers)
      .flatMap { countryCode =>
        val currencies = config(countryCode)

        val selected = userAnswers
          .get(ImportCurrencyPage)
          .flatMap(code => currencies.find(_.code == code))
          .orElse(userAnswers.get(RefundingCurrencyPage).flatMap(code => currencies.find(_.code == code)))

        selected.orElse(currencies.headOption).map { case Currency(name, _, symbol) =>
          val key = s"refundingCurrency.$name"
          (if (messages.isDefinedAt(key)) messages(key, symbol) else humanizeName(name), symbol)
        }
      }
      .getOrElse(default)
  }

  /** Return the symbol for a currency code (e.g. "EUR" -> "€"). Falls back to "" and logs a warning if the code isn't configured. */
  def symbolForCode(code: String, config: Map[String, Seq[Currency]]): String =
    config.values.flatten.find(_.code == code).map(_.symbol).getOrElse {
      logger.warn(s"No currency symbol configured for currency code: $code")
      ""
    }

  /** Return the symbol for a total across items: only when all items share one currency, otherwise "". */
  def symbolForTotal(items: List[PurchaseImport], config: Map[String, Seq[Currency]]): String =
    items.flatMap(_.currencyCode).distinct match {
      case List(code) => symbolForCode(code, config)
      case _          => ""
    }
}
