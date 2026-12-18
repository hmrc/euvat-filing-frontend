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
import config.FrontendAppConfig
import models.{ApplicationDetails, Currency}
import play.api.i18n.{Lang, Messages, MessagesApi}
import viewmodels.view.ClaimSummaryViewModel

import java.time.LocalDateTime

class ClaimSummaryViewModelSpec extends SpecBase {

  private val application = applicationBuilder().build()
  private val config = application.injector.instanceOf[FrontendAppConfig]
  private implicit val msgs: Messages = messages(application)

  private val currencies = Seq(Currency("GBP", "United Kingdom, Pounds"))

  private val details = ApplicationDetails(
    applicationId              = 1L,
    applicationNumber          = Some("XI0000000001437940"),
    applicationLanguage        = Some("en"),
    refundingCountryCode       = Some("EE"),
    applicationVersion         = None,
    periodStartDate            = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
    periodEndDate              = Some(LocalDateTime.of(2025, 9, 30, 0, 0)),
    applicantVatRegNumber      = None,
    applicantEmailAddress      = Some("test@email.com"),
    applicantTelephoneNumber   = Some("07123456789"),
    representativeId           = None,
    representativeIdType       = None,
    representativeCountry      = None,
    representativeEmailAddress = None,
    representativeTelephoneNum = None,
    bankAccountOwnerName       = Some("Joe bloggs"),
    bankAccountOwnerType       = Some("applicant"),
    bankAccountCurrencyCode    = Some("GBP"),
    ibanCode                   = Some("******************6819"),
    bicCode                    = Some("*******L25B"),
    businessActivityCode1      = Some("7659"),
    businessActivityCode2      = Some("1234"),
    businessActivityCode3      = Some("5678"),
    messageId                  = None,
    correlationId              = None,
    cipherText                 = None,
    encryptionStatus           = None,
    updateSeqNumber            = 1,
    applicationStatus          = None,
    submissionStatus           = None
  )

  private def build(d: ApplicationDetails = details)(implicit m: Messages) =
    ClaimSummaryViewModel(d, currencies, config)

  "ClaimSummaryViewModel" - {

    "sets the applicationId from the application details" in {
      build().applicationId mustBe 1L
    }

    "sets the reference from the application number" in {
      build().reference mustBe "XI0000000001437940"
    }

    "builds all claim details rows in order when every field is present" in {
      val rows = build().claimDetailsRows
      rows.map(_._1) mustBe Seq(
        "EU member state",
        "Language",
        "Refund period start date",
        "Refund period end date",
        "Email address",
        "Phone number",
        "First SIC code",
        "Second SIC code",
        "Third SIC code"
      )
      rows.map(_._2) mustBe Seq(
        Some("Estonia"),
        Some("English"),
        Some("January 2025"),
        Some("September 2025"),
        Some("test@email.com"),
        Some("07123456789"),
        Some("7659"),
        Some("1234"),
        Some("5678")
      )
    }

    "shows Not provided for phone, second and third SIC code when blank" in {
      val rows = build(
        details.copy(
          applicantTelephoneNumber = None,
          businessActivityCode2    = None,
          businessActivityCode3    = None
        )
      ).claimDetailsRows

      rows must have size 9
      rows(5)._2 mustBe Some("Not provided")
      rows(7)._2 mustBe Some("Not provided")
      rows(8)._2 mustBe Some("Not provided")
    }

    "builds the bank details rows with masked values passed through" in {
      val rows = build().bankDetailsRows
      rows.map(_._1) mustBe Seq("Account holder", "Account name", "BIC or SWIFT code", "IBAN", "Account currency")
      rows.map(_._2) mustBe Seq(
        Some("Applicant (you)"),
        Some("Joe bloggs"),
        Some("*******L25B"),
        Some("******************6819"),
        Some("United Kingdom (pounds)")
      )
    }

    "shows a representative account holder as third party" in {
      build(details.copy(bankAccountOwnerType = Some("representative"))).bankDetailsRows.head._2 mustBe
        Some("Third party (someone else)")
    }

    "falls back to the raw code for an unknown language" in {
      build(details.copy(applicationLanguage = Some("xx"))).claimDetailsRows(1)._2 mustBe Some("xx")
    }

    "falls back to the raw code for an unknown currency" in {
      build(details.copy(bankAccountCurrencyCode = Some("XXX"))).bankDetailsRows.last._2 mustBe Some("XXX")
    }

    "has no actions on any row" in {
      val vm = build()
      (vm.claimDetailsRows ++ vm.bankDetailsRows).foreach(_._3 mustBe empty)
    }

    "uses Welsh country names when the language is Welsh" in {
      val welsh = application.injector.instanceOf[MessagesApi].preferred(Seq(Lang("cy")))
      val country = build()(welsh).claimDetailsRows.head._2
      country mustBe config.countriesInEUWelsh.get("EE")
    }
  }
}
