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
import controllers.purchase.routes as purchaseRoutes
import models.*
import pages.*
import pages.claim.{CountryChangedPage, RefundingCountryNamePage, RefundingCountryPage}
import pages.purchase.*
import pages.warning.SupplierVatRegistrationWarningPage
import play.api.Configuration
import play.api.mvc.Call
import utils.{ConfigPurchaseOrImportMapping, CurrencyConfig}

class PurchaseNavigatorSpec extends SpecBase {

  val navigator = new PurchaseNavigator(
    new CurrencyConfig(
      Configuration(
        ConfigFactory.parseString("""
          currency.mapping {
            BG = ["bulgarianLev|BGN|лв"]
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
  )
  val userAnswers: UserAnswers = emptyUserAnswers

  "Navigator" - {

    "in Normal mode" - {
      "must go from PurchaseTypePage to DescribeItemsOnInvoiceController" in {
        val ua = userAnswers.set(PurchaseTypePage, PurchaseOrImportType.values.head).success.value
        navigator.navigateFromPurchaseTypePage(NormalMode)(ua) mustBe
          purchaseRoutes.DescribeItemsOnInvoiceController.onPageLoad(NormalMode)
      }

      "must go from PurchaseTypePage to JourneyRecoveryController if no answer is present" in {
        navigator.navigateFromPurchaseTypePage(NormalMode)(userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from PurchaseTypePage to PurchaseSubTypeController when mapping exists for country" in {
        val fakePurchaseConfig = new ConfigPurchaseOrImportMapping() {
          override def subcodesFor(country: String, parentKey: String): Seq[(String, String)] =
            if (country == "AT" && parentKey == Fuel.toString) Seq(("1", "purchase.sub.fuel.1")) else Seq.empty
        }

        val nav = new PurchaseNavigator(
          new CurrencyConfig(Configuration(ConfigFactory.parseString("""currency.mapping = {}"""))),
          fakePurchaseConfig
        )

        val ua = userAnswers.set(RefundingCountryPage, "AT").success.value.set(PurchaseTypePage, Fuel).success.value
        nav.navigateFromPurchaseTypePage(NormalMode)(ua) mustBe
          purchaseRoutes.PurchaseSubTypeController.onPageLoad(PurchaseOrImportType.urlSlugForPurchaseImportType(Fuel), NormalMode)
      }

      "must go from PurchaseTypePage to InvoiceTypeController when mapping is empty for country" in {
        val fakePurchaseConfig: ConfigPurchaseOrImportMapping = new ConfigPurchaseOrImportMapping() {
          override def subcodesFor(country: String, parentKey: String): Seq[Nothing] = Seq.empty
        }

        val nav = new PurchaseNavigator(
          new CurrencyConfig(Configuration(ConfigFactory.parseString("""currency.mapping = {}"""))),
          fakePurchaseConfig
        )

        val ua = userAnswers.set(RefundingCountryPage, "AT").success.value.set(PurchaseTypePage, Fuel).success.value
        nav.navigateFromPurchaseTypePage(NormalMode)(ua) mustBe
          purchaseRoutes.InvoiceTypeController.onPageLoad(NormalMode)
      }

      "must go from PurchaseTypePage to PurchaseSubTypeController when country stored as name-only string is used" in {
        val fakePurchaseConfig = new ConfigPurchaseOrImportMapping() {
          override def subcodesFor(country: String, parentKey: String): Seq[(String, String)] =
            if (country == "Austria" && parentKey == Fuel.toString) Seq(("1", "purchase.sub.fuel.1")) else Seq.empty
        }

        val nav = new PurchaseNavigator(
          new CurrencyConfig(Configuration(ConfigFactory.parseString("""currency.mapping = {}"""))),
          fakePurchaseConfig
        )

        val ua = userAnswers.set(RefundingCountryNamePage, "Austria").success.value.set(PurchaseTypePage, Fuel).success.value
        nav.navigateFromPurchaseTypePage(NormalMode)(ua) mustBe
          purchaseRoutes.PurchaseSubTypeController.onPageLoad(PurchaseOrImportType.urlSlugForPurchaseImportType(Fuel), NormalMode)
      }

      "must go from PurchaseTypePage to InvoiceTypeController when country stored as name-only and mapping empty" in {
        val fakePurchaseConfig: ConfigPurchaseOrImportMapping = new ConfigPurchaseOrImportMapping() {
          override def subcodesFor(country: String, parentKey: String): Seq[Nothing] = Seq.empty
        }

        val nav = new PurchaseNavigator(
          new CurrencyConfig(Configuration(ConfigFactory.parseString("""currency.mapping = {}"""))),
          fakePurchaseConfig
        )

        val ua = userAnswers.set(RefundingCountryNamePage, "Austria").success.value.set(PurchaseTypePage, Fuel).success.value
        nav.navigateFromPurchaseTypePage(NormalMode)(ua) mustBe
          purchaseRoutes.InvoiceTypeController.onPageLoad(NormalMode)
      }

      "must go from PurchaseSubCategoryPage to InvoiceTypeController when PurchaseType is Other and subcategory ends with 99" in {
        val ua = userAnswers.set(PurchaseTypePage, Other).success.value.set(PurchaseSubCategoryPage, "1.99").success.value
        navigator.navigateFromPurchaseSubCategoryPage(NormalMode, ua) mustBe
          purchaseRoutes.InvoiceTypeController.onPageLoad(NormalMode)
      }

      "must go from PurchaseSubCategoryPage to InvoiceTypeController when PurchaseType is not Other" in {
        val ua = userAnswers.set(PurchaseTypePage, Fuel).success.value.set(PurchaseSubCategoryPage, "1").success.value
        navigator.navigateFromPurchaseSubCategoryPage(NormalMode, ua) mustBe
          purchaseRoutes.InvoiceTypeController.onPageLoad(NormalMode)
      }

      "must go from InvoiceNumberPage to InvoiceDateController in normal flow (no warning marker)" in {
        val ua = userAnswers.remove(SupplierVatRegistrationWarningPage).success.value
        navigator.navigateFromInvoiceNumberPage(NormalMode)(ua) mustBe
          purchaseRoutes.InvoiceDateController.onPageLoad(NormalMode)
      }

      "must go from SupplierAddressPage to SupplierTaxNumberCheckController if country is Germany" in {
        val ua = userAnswers.set(RefundingCountryPage, "DE").success.value
        navigator.navigateFromSupplierAddressPage(NormalMode)(ua) mustBe purchaseRoutes.SupplierTaxNumberCheckController.onPageLoad(NormalMode)
      }

      "must go from SupplierAddressPage to SupplierVatRegCheckController if country is not Germany and invoice type is simplified" in {
        val ua = userAnswers.set(RefundingCountryPage, "FR").success.value.set(InvoiceTypePage, InvoiceType.SimplifiedInvoice).success.value
        navigator.navigateFromSupplierAddressPage(NormalMode)(ua) mustBe purchaseRoutes.SupplierVatRegCheckController.onPageLoad(NormalMode)
      }

      "must go from SupplierAddressPage to SupplierVatRegistrationNumberController if country is not Germany and invoice type is standard" in {
        val ua = userAnswers.set(RefundingCountryPage, "FR").success.value.set(InvoiceTypePage, InvoiceType.StandardInvoice).success.value
        navigator.navigateFromSupplierAddressPage(NormalMode)(ua) mustBe purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(NormalMode)
      }

      "must go from SupplierVatRegCheckPage to RefundingCurrencyController if no selected and the country has more than one currency" in {
        val ua = userAnswers
          .set(SupplierVatRegCheckPage, false)
          .success
          .value
          .set(RefundingCountryPage, "EE")
          .success
          .value
        navigator.navigateFromSupplierVatRegCheckPage(NormalMode)(ua) mustBe
          purchaseRoutes.RefundingCurrencyController.onPageLoad(NormalMode)
      }

      "must go from SupplierVatRegCheckPage to TotalPurchaseAmountBeforeVatController if no selected" in {
        val ua = userAnswers
          .set(SupplierVatRegCheckPage, false)
          .success
          .value
          .set(RefundingCountryPage, "AT")
          .success
          .value
        navigator.navigateFromSupplierVatRegCheckPage(NormalMode)(ua) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }

      "must go from SupplierVatRegCheckPage to SupplierVatRegistrationNumberController if yes selected" in {
        val ua = userAnswers.set(SupplierVatRegCheckPage, true).success.value
        navigator.navigateFromSupplierVatRegCheckPage(NormalMode)(ua) mustBe
          purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(NormalMode)
      }

      "must go from SupplierTaxNumberCheckPage to SupplierVatRegistrationController if VAT registration number is selected" in {
        val ua = userAnswers.set(SupplierTaxNumberCheckPage, SupplierTaxNumberCheck.VatRegistrationNumber).success.value
        navigator.navigateFromSupplierTaxNumberCheckPage(NormalMode)(ua) mustBe
          purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(NormalMode)
      }

      "must go from SupplierTaxNumberCheckPage to SupplierTaxIdentifierNumberController if tax identifier number is selected" in {
        val ua = userAnswers.set(SupplierTaxNumberCheckPage, SupplierTaxNumberCheck.TaxIdentifierNumber).success.value
        navigator.navigateFromSupplierTaxNumberCheckPage(NormalMode)(ua) mustBe
          purchaseRoutes.SupplierTaxIdentifierNumberController.onPageLoad(NormalMode)
      }

      "must go from SupplierTaxNumberCheckPage to TotalPurchaseAmountBeforeVatController if neither is selected" in {
        val ua = userAnswers.set(SupplierTaxNumberCheckPage, SupplierTaxNumberCheck.Neither).success.value
        navigator.navigateFromSupplierTaxNumberCheckPage(NormalMode)(ua) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }

      "must go from SupplierTaxNumberCheckPage to JourneyRecoveryController if no answer is present" in {
        navigator.navigateFromSupplierTaxNumberCheckPage(NormalMode)(userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from SupplierVatRegistrationNumberPage to TotalPurchaseAmountBeforeVatController" in {
        val ua = userAnswers.set(RefundingCountryPage, "AT").success.value
        navigator.navigateFromSupplierVatRegistrationPage()(ua) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }

      "must go from SupplierVatRegistrationNumberPage to RefundingCurrencyController when country has more than one currency" in {
        val ua = userAnswers.set(RefundingCountryPage, "EE").success.value
        navigator.navigateFromSupplierVatRegistrationPage()(ua) mustBe
          purchaseRoutes.RefundingCurrencyController.onPageLoad(NormalMode)
      }

      "must go from navigateFromSupplierTaxIdentifierNumberPage to TotalPurchaseAmountBeforeVatController" in {
        val ua = userAnswers.set(RefundingCountryPage, "AT").success.value
        navigator.navigateFromSupplierTaxIdentifierNumberPage()(ua) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }

      "must go from RefundingCurrencyPage to TotalPurchaseAmountBeforeVatController" in {
        navigator.navigateFromRefundingCurrencyPage(NormalMode)(userAnswers) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }
    }

    "in Check mode" - {
      "must go from PurchaseTypePage to DescribeItemsOnInvoiceController" in {
        val ua = userAnswers.set(PurchaseTypePage, PurchaseOrImportType.values.head).success.value
        navigator.navigateFromPurchaseTypePage(CheckMode)(ua) mustBe
          purchaseRoutes.DescribeItemsOnInvoiceController.onPageLoad(CheckMode)
      }

      "must go from PurchaseTypePage to JourneyRecoveryController if no answer is present" in {
        navigator.navigateFromPurchaseTypePage(CheckMode)(userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from PurchaseTypePage to PurchaseSubTypeController when mapping exists for country" in {
        val fakePurchaseConfig = new ConfigPurchaseOrImportMapping() {
          override def subcodesFor(country: String, parentKey: String): Seq[(String, String)] =
            if (country == "AT" && parentKey == Fuel.toString) Seq(("1", "purchase.sub.fuel.1")) else Seq.empty
        }

        val nav = new PurchaseNavigator(
          new CurrencyConfig(Configuration(ConfigFactory.parseString("""currency.mapping = {}"""))),
          fakePurchaseConfig
        )

        val ua = userAnswers.set(RefundingCountryPage, "AT").success.value.set(PurchaseTypePage, Fuel).success.value
        nav.navigateFromPurchaseTypePage(CheckMode)(ua) mustBe
          purchaseRoutes.PurchaseSubTypeController.onPageLoad(PurchaseOrImportType.urlSlugForPurchaseImportType(Fuel), CheckMode)
      }

      "must go from PurchaseTypePage to CheckYourPurchaseDetailsController when mapping is empty for country" in {
        val fakePurchaseConfig: ConfigPurchaseOrImportMapping = new ConfigPurchaseOrImportMapping() {
          override def subcodesFor(country: String, parentKey: String): Seq[Nothing] = Seq.empty
        }

        val nav = new PurchaseNavigator(
          new CurrencyConfig(Configuration(ConfigFactory.parseString("""currency.mapping = {}"""))),
          fakePurchaseConfig
        )

        val ua = userAnswers.set(RefundingCountryPage, "AT").success.value.set(PurchaseTypePage, Fuel).success.value
        nav.navigateFromPurchaseTypePage(CheckMode)(ua) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from PurchaseSubCategoryPage to InvoiceTypeController when PurchaseType is Other and subcategory ends with 99" in {
        val ua = userAnswers.set(PurchaseTypePage, Other).success.value.set(PurchaseSubCategoryPage, "1.99").success.value
        navigator.navigateFromPurchaseSubCategoryPage(CheckMode, ua) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from InvoiceNumberPage to SupplierTaxIdentifierNumberController" in {
        val ua = userAnswers.set(SupplierTaxIdentifierNumberPage, "456").success.value
        navigator.navigateFromInvoiceNumberPage(CheckMode)(ua) mustBe
          purchaseRoutes.SupplierTaxIdentifierNumberController.onPageLoad(CheckMode)
      }

      "must go from InvoiceNumberPage to the supplier VRN number page when marker is true" in {
        val ua = userAnswers.set(SupplierVatRegistrationNumberPage, "123").success.value
        navigator.navigateFromInvoiceNumberPage(CheckMode)(ua) mustBe
          purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(CheckMode)
      }

      "must go from InvoiceNumberPage to CYA purchase page" in {
        navigator.navigateFromInvoiceNumberPage(CheckMode)(userAnswers) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from SupplierAddressPage to SupplierTaxNumberCheckController in CheckMode if country is Germany" in {
        val ua = userAnswers.set(RefundingCountryPage, "DE").success.value
        navigator.navigateFromSupplierAddressPage(CheckMode)(ua) mustBe purchaseRoutes.SupplierTaxNumberCheckController.onPageLoad(CheckMode)
      }

      "must go from SupplierAddressPage to SupplierVatRegCheckController in CheckMode if country is not Germany and simplified invoice" in {
        val ua = userAnswers
          .set(RefundingCountryPage, "AT")
          .success
          .value
          .set(InvoiceTypePage, InvoiceType.SimplifiedInvoice)
          .success
          .value
        navigator.navigateFromSupplierAddressPage(CheckMode)(ua) mustBe purchaseRoutes.SupplierVatRegCheckController.onPageLoad(CheckMode)
      }

      "must go from SupplierAddressPage to SupplierVatRegistrationNumberController in CheckMode when country is not DE and invoice type is standard" in {
        val ua = userAnswers.set(RefundingCountryPage, "FR").success.value.set(InvoiceTypePage, InvoiceType.StandardInvoice).success.value
        navigator.navigateFromSupplierAddressPage(CheckMode)(ua) mustBe purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(CheckMode)
      }

      "must go from SupplierAddressPage to SupplierVatRegCheckController if country is missing and no invoice type" in {
        navigator.navigateFromSupplierAddressPage(CheckMode)(userAnswers) mustBe
          purchaseRoutes.SupplierVatRegCheckController.onPageLoad(CheckMode)
      }

      "must go from SupplierAddressPage to SupplierVatRegistrationNumberController in CheckMode if country is not Germany and standard invoice" in {
        val ua = userAnswers
          .set(RefundingCountryPage, "AT")
          .success
          .value
          .set(InvoiceTypePage, InvoiceType.StandardInvoice)
          .success
          .value
        navigator.navigateFromSupplierAddressPage(CheckMode)(ua) mustBe purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(CheckMode)
      }

      "must go from SupplierVatRegCheckPage to RefundingCurrencyController in CheckMode if no selected and the country has more than one currency" in {
        val ua = userAnswers
          .set(SupplierVatRegCheckPage, false)
          .success
          .value
          .set(RefundingCountryPage, "EE")
          .success
          .value
        navigator.navigateFromSupplierVatRegCheckPage(CheckMode)(ua) mustBe
          purchaseRoutes.RefundingCurrencyController.onPageLoad(CheckMode)
      }

      "must go from SupplierVatRegCheckPage to TotalPurchaseAmountBeforeVatController if no selected" in {
        val ua = userAnswers.set(SupplierVatRegCheckPage, false).success.value
        navigator.navigateFromSupplierVatRegCheckPage(CheckMode)(ua) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(CheckMode)
      }

      "must go from SupplierTaxNumberCheckPage to SupplierVatRegistrationNumberController if VAT registration number is selected" in {
        val ua = userAnswers.set(SupplierTaxNumberCheckPage, SupplierTaxNumberCheck.VatRegistrationNumber).success.value
        navigator.navigateFromSupplierTaxNumberCheckPage(CheckMode)(ua) mustBe
          purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(CheckMode)
      }

      "must go from SupplierTaxNumberCheckPage to SupplierTaxIdentifierNumberController if tax identifier number is selected" in {
        val ua = userAnswers.set(SupplierTaxNumberCheckPage, SupplierTaxNumberCheck.TaxIdentifierNumber).success.value
        navigator.navigateFromSupplierTaxNumberCheckPage(CheckMode)(ua) mustBe
          purchaseRoutes.SupplierTaxIdentifierNumberController.onPageLoad(CheckMode)
      }

      "must go from SupplierTaxNumberCheckPage to JourneyRecoveryController in CheckMode when no answer present" in {
        navigator.navigateFromSupplierTaxNumberCheckPage(CheckMode)(userAnswers) mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from SupplierVatRegistrationNumberPage to CheckYourPurchaseDetailsController" in {
        val ua = userAnswers.set(TotalPurchaseAmountBeforeVatPage, 123).success.value
        navigator.navigateFromSupplierVatRegistrationPage()(ua) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from navigateFromSupplierTaxIdentifierNumberPage to CheckYourPurchaseDetailsController" in {
        val ua = userAnswers.set(TotalPurchaseAmountBeforeVatPage, 123).success.value
        navigator.navigateFromSupplierTaxIdentifierNumberPage()(ua) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from RefundingCurrencyPage to RefundPeriodController in CheckMode if CountryChangedPage is true" in {
        val ua = userAnswers.set(CountryChangedPage, true).success.value
        navigator.navigateFromRefundingCurrencyPage(CheckMode)(ua) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from RefundingCurrencyPage to CheckYourPurchaseDetailsController in CheckMode if CountryChangedPage is not set" in {
        navigator.navigateFromRefundingCurrencyPage(CheckMode)(userAnswers) mustBe
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
      }

      "must go from RefundingCurrencyPage to TotalPurchaseAmountBeforeVatController in CheckMode when country is EE and currency changed" in {
        val ua = userAnswers
          .set(RefundingCountryPage, "EE")
          .success
          .value
          .set(CurrencyChangedPage, true)
          .success
          .value

        navigator.navigateFromRefundingCurrencyPage(CheckMode)(ua) mustBe
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(CheckMode)
      }
    }

  }

  "PurchaseNavigator sub category urls" - {

    "must build the sub category page url for every sub category slug" in {
      Seq(
        "fuel-type",
        "fuel-type-or-vehicle",
        "vehicle-use",
        "what-transport-cost",
        "who-food-drink-for",
        "cost-for-publicity-purposes",
        "property-purchase-type",
        "property-cost-type"
      ).foreach { slug =>
        PurchaseNavigator.subCategoryPage(slug, NormalMode) mustBe Call("GET", s"/file-eu-vat/purchase/$slug")
      }
    }

    "must use the change url in CheckMode" in {
      PurchaseNavigator.subCategoryPage("who-food-drink-for", CheckMode) mustBe Call("GET", "/file-eu-vat/purchase/change-who-food-drink-for")
    }

    "must post the sub category from the same url" in {
      PurchaseNavigator.subCategorySubmit("who-food-drink-for", NormalMode) mustBe Call("POST", "/file-eu-vat/purchase/who-food-drink-for")
      PurchaseNavigator.subCategorySubmit("who-food-drink-for", CheckMode) mustBe Call("POST", "/file-eu-vat/purchase/change-who-food-drink-for")
    }
  }
}
