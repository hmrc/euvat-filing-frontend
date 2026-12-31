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

package navigation

import base.SpecBase
import com.typesafe.config.ConfigFactory
import controllers.claim.routes as claimRoutes
import controllers.imports.routes as importRoutes
import controllers.purchase.routes as purchaseRoutes
import models.*
import models.PurchaseOrImport.Import
import pages.*
import pages.bankdetails.*
import pages.claim.*
import pages.imports.*
import pages.purchase.*
import play.api.Configuration
import queries.{JourneyAppIdQuery, JourneyVrnQuery, PurchaseImportTotalItemsQuery}
import utils.{ConfigLanguageMapping, ConfigPurchaseOrImportMapping, CurrencyConfig}

class NavigatorSpec extends SpecBase {

  val navigator = new Navigator(
    new ClaimNavigator(
      new ConfigLanguageMapping(
        Configuration(
          ConfigFactory.parseString("""
              language.mapping {
                AT = ["german", "english"]
                BE = ["english", "german", "french", "dutch"]
                CZ = ["czech"]
              }
            """)
        )
      )
    ),
    new PurchaseNavigator(
      new CurrencyConfig(
        Configuration(
          ConfigFactory.parseString("""
              currency.mapping {
                BG = ["euro|EUR|€", "bulgarianLev|BGN|лв"]
                EE = ["euro|EUR|€", "estonianKroon|EEK|kr"]
                AT = ["euro|EUR|€"]
              }
            """)
        )
      ),
      new ConfigPurchaseOrImportMapping(
        Configuration(
          ConfigFactory.parseString("""
              purchase.mapping {
                DE = ["parent|sub1|purchase.sub.parent.sub1"]
              }
            """)
        )
      )
    ),
    new ImportNavigator(
      new CurrencyConfig(
        Configuration(
          ConfigFactory.parseString("""
              currency.mapping {
                BG = ["euro|EUR|€", "bulgarianLev|BGN|лв"]
                EE = ["euro|EUR|€", "estonianKroon|EEK|kr"]
                AT = ["euro|EUR|€"]
              }
            """)
        )
      ),
      new ConfigPurchaseOrImportMapping(
        Configuration(
          ConfigFactory.parseString("""
              purchase.mapping {
                DE = ["parent|sub1|purchase.sub.parent.sub1"]
              }
            """)
        )
      )
    ),
    new SupportingDocumentsNavigator()
  )

  private val userAnswers: UserAnswers = emptyUserAnswers

  "Navigator" - {

    "in Normal mode" - {
      "must go from RefundPeriodPage to ContactDetailsController" in {
        navigator.nextPage(RefundPeriodPage, NormalMode, userAnswers) mustBe
          claimRoutes.ContactDetailsController.onPageLoad(NormalMode)
      }

      "must go from ContactDetailsPage to BusinessActivityController" in {
        navigator.nextPage(ContactDetailsPage, NormalMode, userAnswers) mustBe
          claimRoutes.BusinessActivityController.onPageLoad(NormalMode)
      }

      "must go from BusinessActivityCodeThreePage to BusinessActivityThreeController" in {
        navigator.nextPage(BusinessActivityCodeThreePage, NormalMode, userAnswers) mustBe
          claimRoutes.BusinessActivityThreeController.onPageLoad()
      }

      "must go from PurchaseOrImportPage to ImportTypeController when Import selected" in {
        val ua = userAnswers.set(PurchaseOrImportPage, PurchaseOrImport.Purchase).success.value
        navigator.nextPage(PurchaseOrImportPage, NormalMode, ua) mustBe
          purchaseRoutes.PurchaseTypeController.onPageLoad(NormalMode)
      }

      "must go from PurchaseOrImportPage to ImportTypeController when Import is selected" in {
        val answers = userAnswers.set(PurchaseOrImportPage, Import).success.value

        navigator.nextPage(PurchaseOrImportPage, NormalMode, answers) mustBe
          importRoutes.ImportTypeController.onPageLoad(NormalMode)
      }

      "must go from PurchaseOrImportPage to Journey Recovery when nothing is selected" in {
        navigator.nextPage(PurchaseOrImportPage, NormalMode, userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from DescribeItemsOnInvoicePage to InvoiceTypeController" in {
        navigator.nextPage(DescribeItemsOnInvoicePage, NormalMode, userAnswers) mustBe
          purchaseRoutes.InvoiceTypeController.onPageLoad(NormalMode)
      }

      "must go from InvoiceTypePage to InvoiceNumberController" in {
        navigator.nextPage(InvoiceTypePage, NormalMode, userAnswers) mustBe
          purchaseRoutes.InvoiceNumberController.onPageLoad(NormalMode)
      }

      "must go from InvoiceDatePage to SuppliersNameController" in {
        navigator.nextPage(InvoiceDatePage, NormalMode, userAnswers) mustBe
          purchaseRoutes.SuppliersNameController.onPageLoad(NormalMode)
      }

      "must go from SuppliersNamePage to SupplierAddressController" in {
        navigator.nextPage(SuppliersNamePage, NormalMode, userAnswers) mustBe
          purchaseRoutes.SupplierAddressController.onPageLoad(NormalMode)
      }

      "must go from SupplierTaxIdentifierNumberPage to TotalPurchaseAmountBeforeVatController" in {
        navigator.nextPage(SupplierTaxIdentifierNumberPage, NormalMode, userAnswers) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }

      "must go from TotalPurchaseAmountBeforeVatPage to TotalVatPaidController" in {
        navigator.nextPage(TotalPurchaseAmountBeforeVatPage, NormalMode, userAnswers) mustBe
          purchaseRoutes.TotalVatPaidController.onPageLoad(NormalMode)
      }

      "must go from TotalVatPaidPage to TotalVatClaimController" in {
        navigator.nextPage(TotalVatPaidPage, NormalMode, userAnswers) mustBe
          purchaseRoutes.TotalVatClaimController.onPageLoad(NormalMode)
      }

      "must go from TotalVatClaimPage to CheckYourPurchaseDetailsController" in {
        navigator.nextPage(TotalVatClaimPage, NormalMode, userAnswers) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from DescribeItemsOnImportDocPage to SadReferenceCheckController" in {
        navigator.nextPage(DescribeItemsOnImportDocPage, NormalMode, userAnswers) mustBe
          importRoutes.SadReferenceCheckController.onPageLoad(NormalMode)
      }

      "must go from SadReferenceCheckPage to SadReferenceNumberController when the user has a SAD reference" in {
        val answers = userAnswers.set(SadReferenceCheckPage, true).success.value

        navigator.nextPage(SadReferenceCheckPage, NormalMode, answers) mustBe
          importRoutes.SadReferenceNumberController.onPageLoad(NormalMode)
      }

      "must go from SadReferenceCheckPage to ImportDetailsInfoController when the user has no SAD reference" in {
        val answers = userAnswers.set(SadReferenceCheckPage, false).success.value

        navigator.nextPage(SadReferenceCheckPage, NormalMode, answers) mustBe
          importRoutes.ImportDetailsInfoController.onPageLoad(NormalMode)
      }

      "must go from SadReferenceCheckPage to Journey Recovery when the question is unanswered" in {
        navigator.nextPage(SadReferenceCheckPage, NormalMode, userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from SadReferenceNumberPage to ImportDateController" in {
        navigator.nextPage(SadReferenceNumberPage, NormalMode, userAnswers) mustBe
          importRoutes.ImportDateController.onPageLoad(NormalMode)
      }

      "must go from ImportDetailsInfoPage to ImportDateController" in {
        navigator.nextPage(ImportDetailsInfoPage, NormalMode, userAnswers) mustBe
          importRoutes.ImportDateController.onPageLoad(NormalMode)
      }

      "must go from ImportDatePage to ImportSuppliersNameController" in {
        navigator.nextPage(ImportDatePage, NormalMode, userAnswers) mustBe
          importRoutes.ImportSuppliersNameController.onPageLoad(NormalMode)
      }

      "must go from ImportSuppliersNamePage to ImportSupplierAddressController when the country requires currency selection" in {
        val answers = userAnswers.set(RefundingCountryPage, "EE").success.value

        navigator.nextPage(ImportSuppliersNamePage, NormalMode, answers) mustBe
          importRoutes.ImportSupplierAddressController.onPageLoad(NormalMode)
      }

      "must go from ImportCurrencyPage to TotalAmountWithoutVatController" in {
        navigator.nextPage(ImportCurrencyPage, NormalMode, userAnswers) mustBe
          importRoutes.TotalAmountWithoutVatController.onPageLoad(NormalMode)
      }

      "must go from TotalAmountWithoutVatPage to TotalVatPaidImportController" in {
        navigator.nextPage(TotalAmountWithoutVatPage, NormalMode, userAnswers.set(TotalAmountWithoutVatPage, BigDecimal(100)).success.value) mustBe
          importRoutes.TotalVatPaidImportController.onPageLoad(NormalMode)
      }

      "must go from TotalVatPaidImportPage to TotalVatClaimController" in {
        navigator.nextPage(TotalVatPaidImportPage, NormalMode, userAnswers.set(TotalVatPaidImportPage, BigDecimal(20)).success.value) mustBe
          controllers.imports.routes.TotalVatClaimController.onPageLoad(NormalMode)
      }

      "must go from RemoveItemPage to TaskListDashboardController when 'Yes' and it's the last item" in {
        val answers = userAnswers
          .set(RemoveItemPage, true)
          .success
          .value
          .set(PurchaseImportTotalItemsQuery, 1)
          .success
          .value

        navigator.nextPage(RemoveItemPage, NormalMode, answers) mustBe
          controllers.routes.TaskListDashboardController.onPageLoad()
      }

      "must go from RemoveItemPage to PurchaseImportSummaryController when 'No' " in {
        val answers = userAnswers
          .set(RemoveItemPage, false)
          .success
          .value
          .set(PurchaseImportTotalItemsQuery, 1)
          .success
          .value

        navigator.nextPage(RemoveItemPage, NormalMode, answers) mustBe
          controllers.routes.PurchaseImportSummaryController.onPageLoad(NormalMode)
      }

      "must go from RemoveItemPage to PurchaseImportSummaryController when 'Yes' and it's not the last item" in {
        val answers = userAnswers
          .set(RemoveItemPage, true)
          .success
          .value
          .set(PurchaseImportTotalItemsQuery, 2)
          .success
          .value

        navigator.nextPage(RemoveItemPage, NormalMode, answers) mustBe
          controllers.routes.PurchaseImportSummaryController.onPageLoad(NormalMode)
      }

      "must go from RemoveItemPage to PurchaseImportSummaryController when item count is missing" in {
        val answers = userAnswers.set(RemoveItemPage, true).success.value

        navigator.nextPage(RemoveItemPage, NormalMode, answers) mustBe
          controllers.routes.PurchaseImportSummaryController.onPageLoad(NormalMode)
      }

      "must go from RemoveItemPage to Journey Recovery when there is no answer " in {
        navigator.nextPage(RemoveItemPage, NormalMode, userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from AccountHolderPage to BankDetailsController" in {
        navigator.nextPage(AccountHolderPage, NormalMode, userAnswers) mustBe
          controllers.bankdetails.routes.BankDetailsController.onPageLoad(NormalMode)
      }

      "must go from BankDetailsPage to CheckYourBankDetailsController" in {
        navigator.nextPage(BankDetailsPage, NormalMode, userAnswers) mustBe
          controllers.bankdetails.routes.CheckYourBankDetailsController.onPageLoad()
      }

      "must go from a page that doesn't exist in the route map to Index" in {
        case object UnknownPage extends Page
        val ua = userAnswers
          .set(JourneyVrnQuery, "123")
          .success
          .value
          .set(JourneyAppIdQuery, 123)
          .success
          .value
        navigator.nextPage(UnknownPage, NormalMode, ua) mustBe controllers.routes.IndexController.onPageLoad("123", 123)
      }

      "must throw error that doesn't exist in the route map to Index" in {
        case object UnknownPage extends Page
        val exception = intercept[IllegalAccessException] {
          navigator.nextPage(UnknownPage, NormalMode, userAnswers)
        }

        exception.getMessage mustBe "Missing or invalid Vrn"
      }
    }

    "in Check mode" - {
      "must go from RefundPeriodPage to CheckYourClaimDetailsController" in {
        navigator.nextPage(claim.RefundPeriodPage, CheckMode, userAnswers) mustBe
          claimRoutes.CheckYourClaimDetailsController.onPageLoad()
      }

      "must go from ContactDetailsPage to CheckYourClaimDetailsController" in {
        navigator.nextPage(ContactDetailsPage, CheckMode, userAnswers) mustBe
          claimRoutes.CheckYourClaimDetailsController.onPageLoad()
      }

      "must go from BusinessActivityCodeThreePage to BusinessActivityThreeController" in {
        navigator.nextPage(BusinessActivityCodeThreePage, CheckMode, userAnswers) mustBe
          claimRoutes.BusinessActivityThreeController.onPageLoad()
      }

      "must go from DescribeItemsOnInvoicePage to CheckYourPurchaseDetailsController" in {
        navigator.nextPage(DescribeItemsOnInvoicePage, CheckMode, userAnswers) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from InvoiceTypePage to InvoiceNumberController" in {
        navigator.nextPage(InvoiceTypePage, CheckMode, userAnswers) mustBe
          purchaseRoutes.InvoiceNumberController.onPageLoad(CheckMode)
      }

      "must go from InvoiceDatePage to SuppliersNameController" in {
        navigator.nextPage(InvoiceDatePage, CheckMode, userAnswers) mustBe
          purchaseRoutes.SuppliersNameController.onPageLoad(CheckMode)
      }

      "must go from SuppliersNamePage to SupplierAddressController" in {
        navigator.nextPage(SuppliersNamePage, CheckMode, userAnswers) mustBe
          purchaseRoutes.SupplierAddressController.onPageLoad(CheckMode)
      }

      "must go from TotalPurchaseAmountBeforeVatPage to TotalVatPaidController" in {
        navigator.nextPage(TotalPurchaseAmountBeforeVatPage, CheckMode, userAnswers) mustBe
          purchaseRoutes.TotalVatPaidController.onPageLoad(CheckMode)
      }

      "must go from TotalVatPaidPage to TotalVatClaimController" in {
        navigator.nextPage(TotalVatPaidPage, CheckMode, userAnswers) mustBe
          purchaseRoutes.TotalVatClaimController.onPageLoad(CheckMode)
      }

      "must go from TotalVatClaimPage to CheckYourPurchaseDetailsController" in {
        navigator.nextPage(TotalVatClaimPage, CheckMode, userAnswers) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from SadReferenceNumberPage to ImportDetailsInfoController in CheckMode" in {
        navigator.nextPage(SadReferenceNumberPage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must go from ImportDetailsInfoPage to ImportSuppliersNameController in CheckMode" in {
        navigator.nextPage(ImportDetailsInfoPage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must go from DescribeItemsOnImportDocPage to SadReferenceCheckController" in {
        navigator.nextPage(DescribeItemsOnImportDocPage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must go from SadReferenceCheckPage to SadReferenceNumberController when the user has a SAD reference" in {
        val answers = userAnswers.set(SadReferenceCheckPage, true).success.value

        navigator.nextPage(SadReferenceCheckPage, CheckMode, answers) mustBe
          importRoutes.SadReferenceNumberController.onPageLoad(CheckMode)
      }

      "must go from SadReferenceNumberPage to ImportDateController" in {
        navigator.nextPage(SadReferenceNumberPage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must go from ImportDetailsInfoPage to ImportDateController" in {
        navigator.nextPage(ImportDetailsInfoPage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must go from ImportDatePage to ImportSuppliersNameController" in {
        navigator.nextPage(ImportDatePage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must go from ImportSuppliersNamePage to ImportSupplierAddressController in NormalMode" in {
        navigator.nextPage(ImportSuppliersNamePage, CheckMode, userAnswers) mustBe
          importRoutes.CheckYourImportDetailsController.onPageLoad()
      }

      "must delegate from ImportSupplierAddressPage to ImportNavigator in NormalMode" in {
        val answers =
          userAnswers
            .set(RefundingCountryPage, "EE")
            .success
            .value

        navigator.nextPage(ImportSupplierAddressPage, NormalMode, answers) mustBe
          importRoutes.ImportCurrencyController.onPageLoad(NormalMode)
      }

      "must go from ImportSupplierAddressPage to TotalAmountWithoutVatController when currency selection is not required" in {
        val answers =
          userAnswers
            .set(RefundingCountryPage, "AT")
            .success
            .value

        navigator.nextPage(ImportSupplierAddressPage, NormalMode, answers) mustBe
          importRoutes.TotalAmountWithoutVatController.onPageLoad(NormalMode)
      }

      "must go from ImportCurrencyPage to TotalAmountWithoutVatController" in {
        navigator.nextPage(ImportCurrencyPage, CheckMode, userAnswers) mustBe
          importRoutes.TotalAmountWithoutVatController.onPageLoad(CheckMode)
      }

      "must go from TotalAmountWithoutVatPage to TotalVatPaidImportController" in {
        navigator.nextPage(
          TotalAmountWithoutVatPage,
          CheckMode,
          userAnswers.set(TotalAmountWithoutVatPage, BigDecimal(100)).success.value
        ) mustBe
          controllers.imports.routes.TotalVatPaidImportController.onPageLoad(CheckMode)
      }

      "must go from TotalVatPaidImportPage to TotalVatClaimController" in {
        navigator.nextPage(TotalVatPaidImportPage, CheckMode, userAnswers.set(TotalVatPaidImportPage, BigDecimal(20)).success.value) mustBe
          controllers.imports.routes.TotalVatClaimController.onPageLoad(CheckMode)
      }

      "must go from AccountHolderPage to BankDetailsController" in {
        navigator.nextPage(AccountHolderPage, CheckMode, userAnswers) mustBe
          controllers.bankdetails.routes.BankDetailsController.onPageLoad(CheckMode)
      }

      "must go from BankDetailsPage to CheckYourBankDetailsController" in {
        navigator.nextPage(BankDetailsPage, CheckMode, userAnswers) mustBe
          controllers.bankdetails.routes.CheckYourBankDetailsController.onPageLoad()
      }

      "must throw error if illegal user in the edit route map to IndexController" in {
        case object UnknownPage extends Page
        val exception = intercept[IllegalAccessException] {
          navigator.nextPage(UnknownPage, CheckMode, userAnswers)
        }

        exception.getMessage mustBe "Missing or invalid Vrn"
      }

      "must throw error if appId missing in the edit route map to IndexController" in {
        case object UnknownPage extends Page
        val ua = userAnswers.set(JourneyVrnQuery, "456").success.value
        val exception = intercept[IllegalStateException] {
          navigator.nextPage(UnknownPage, CheckMode, ua)
        }

        exception.getMessage mustBe "Missing or invalid appId"
      }

    }

    "in Amend mode" - {

      "must go from a page that doesn't exist yet" in {
        case object UnknownPage extends Page
        val ua = emptyUserAnswers
          .set(JourneyVrnQuery, "999999999")
          .success
          .value
          .set(JourneyAppIdQuery, 999L)
          .success
          .value
        navigator.nextPage(UnknownPage, AmendMode, ua) mustBe
          controllers.routes.IndexController.onPageLoad("999999999", 999L)
      }
    }
  }
}
