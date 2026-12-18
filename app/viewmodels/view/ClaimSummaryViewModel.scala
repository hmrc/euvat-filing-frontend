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

import config.FrontendAppConfig
import models.{ApplicationDetails, Currency, RefundingLanguage}
import play.api.i18n.{Lang, Messages}
import utils.DateTimeFormats.shortMonthYearFormat
import viewmodels.checkAnswers.CheckYourBankDetailsSummary.Row

case class ClaimSummaryViewModel(applicationId: Long, reference: String, claimDetailsRows: Seq[Row], bankDetailsRows: Seq[Row])

object ClaimSummaryViewModel {

  def apply(details: ApplicationDetails, currencies: Seq[Currency], config: FrontendAppConfig)(implicit messages: Messages): ClaimSummaryViewModel =
    ClaimSummaryViewModel(
      applicationId    = details.applicationId,
      reference        = details.applicationNumber.getOrElse(""),
      claimDetailsRows = claimDetailsRows(details, config),
      bankDetailsRows  = bankDetailsRows(details, currencies)
    )

  private def row(labelKey: String, value: Option[String])(implicit messages: Messages): Option[Row] =
    value.map(v => (messages(labelKey), Some(v), Seq.empty))

  private def claimDetailsRows(d: ApplicationDetails, config: FrontendAppConfig)(implicit messages: Messages): Seq[Row] = {
    implicit val lang: Lang = messages.lang
    val countries = if (lang.code == "cy") config.countriesInEUWelsh else config.countriesInEU

    Seq(
      row("checkYourClaimDetails.refundingCountry.subLabel", d.refundingCountryCode.flatMap(countries.get)),
      row("checkYourClaimDetails.refundingLanguage.subLabel", d.applicationLanguage.map(languageLabel)),
      row("claimSummary.refundPeriodStart.label", d.periodStartDate.map(_.format(shortMonthYearFormat()))),
      row("claimSummary.refundPeriodEnd.label", d.periodEndDate.map(_.format(shortMonthYearFormat()))),
      row("checkYourClaimDetails.contactEmail.subLabel", d.applicantEmailAddress),
      optionalRow("checkYourClaimDetails.contactPhone.subLabel", d.applicantTelephoneNumber),
      row("checkYourClaimDetails.businessActivity.subLabel", d.businessActivityCode1),
      optionalRow("checkYourClaimDetails.businessActivity2.subLabel", d.businessActivityCode2),
      optionalRow("checkYourClaimDetails.businessActivity3.subLabel", d.businessActivityCode3)
    ).flatten
  }

  private def optionalRow(labelKey: String, value: Option[String])(implicit messages: Messages): Option[Row] =
    Some((messages(labelKey), Some(value.getOrElse(messages("site.notProvided"))), Seq.empty))

  private def bankDetailsRows(d: ApplicationDetails, currencies: Seq[Currency])(implicit messages: Messages): Seq[Row] =
    Seq(
      row("bankDetails.checkYourBankDetails.accountHolder.label", d.bankAccountOwnerType.map(accountHolderLabel)),
      row("bankDetails.checkYourBankDetails.accountName.label", d.bankAccountOwnerName),
      row("bankDetails.checkYourBankDetails.bic.label", d.bicCode),
      row("bankDetails.checkYourBankDetails.iban.label", d.ibanCode),
      row("bankDetails.checkYourBankDetails.currency.label", d.bankAccountCurrencyCode.map(currencyLabel(_, currencies)))
    ).flatten

  private def languageLabel(code: String)(implicit messages: Messages): String =
    RefundingLanguage.values
      .find(_.code == code)
      .map(lang => messages(s"refundingLanguage.${lang.toString}"))
      .getOrElse(code)

  private def accountHolderLabel(dbValue: String)(implicit messages: Messages): String =
    messages(s"bankDetails.checkYourBankDetails.accountHolder.$dbValue")

  private def currencyLabel(code: String, currencies: Seq[Currency]): String =
    currencies
      .find(_.code == code)
      .map(_.summaryValue)
      .getOrElse(code)
}
