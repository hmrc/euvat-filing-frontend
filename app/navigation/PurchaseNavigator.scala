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

import controllers.purchase.routes as purchaseRoutes
import models.{AmendMode, CheckMode, InvoiceType, Mode, NormalMode, PurchaseOrImportType, SupplierTaxNumberCheck, UserAnswers}
import pages.purchase.*
import play.api.mvc.Call
import queries.{JourneyAppIdQuery, JourneyVrnQuery}
import utils.{ConfigPurchaseOrImportMapping, CountryCode, CurrencyConfig}

import javax.inject.{Inject, Singleton}

@Singleton
class PurchaseNavigator @Inject() (currencyConfig: CurrencyConfig, configPurchaseOrImportMapping: ConfigPurchaseOrImportMapping) {
  def navigateFromPurchaseTypePage(mode: Mode)(userAnswers: UserAnswers): Call =
    (userAnswers.get(PurchaseTypePage), CountryCode.findCountryCode(userAnswers)) match {
      case (Some(purchaseTypeCode), Some(country)) =>
        if (configPurchaseOrImportMapping.subcodesFor(country, purchaseTypeCode.toString).nonEmpty) {
          purchaseRoutes.PurchaseSubTypeController.onPageLoad(PurchaseOrImportType.urlSlugForPurchaseImportType(purchaseTypeCode), mode)
        } else {
          mode match {
            case CheckMode => purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
            case _         => purchaseRoutes.InvoiceTypeController.onPageLoad(mode)
          }
        }
      case (Some(_), None) => purchaseRoutes.DescribeItemsOnInvoiceController.onPageLoad(mode)
      case _               => controllers.routes.JourneyRecoveryController.onPageLoad()
    }

  def navigateFromPurchaseSubCategoryPage(mode: Mode, userAnswers: UserAnswers): Call = {
    userAnswers.get(PurchaseTypePage) match {
      case Some(_) =>
        if (mode == CheckMode) {
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
        } else {
          purchaseRoutes.InvoiceTypeController.onPageLoad(mode)
        }
      case _ => controllers.routes.JourneyRecoveryController.onPageLoad()
    }
  }

  def navigateFromInvoiceNumberPage(mode: Mode)(answers: UserAnswers): Call =
    mode match {
      case NormalMode => purchaseRoutes.InvoiceDateController.onPageLoad(NormalMode)
      case CheckMode =>
        if (answers.get(SupplierVatRegistrationNumberPage).isDefined) {
          purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(CheckMode)
        } else if (answers.get(SupplierTaxIdentifierNumberPage).isDefined) {
          purchaseRoutes.SupplierTaxIdentifierNumberController.onPageLoad(CheckMode)
        } else {
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
        }
      case AmendMode =>
        val vrn = answers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Invalid or missing VRN"))
        val appId = answers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Invalid or missing VRN"))
        controllers.routes.IndexController.onPageLoad(vrn, appId) // TODO RA10.1: default to the amend summary page once built
    }

  def navigateFromSupplierAddressPage(mode: Mode)(userAnswers: UserAnswers): Call = {
    CountryCode.findCountryCode(userAnswers) match {
      case Some("DE") => purchaseRoutes.SupplierTaxNumberCheckController.onPageLoad(mode)
      case _ =>
        userAnswers.get(InvoiceTypePage) match {
          case Some(InvoiceType.StandardInvoice) => purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(mode)
          case _                                 => purchaseRoutes.SupplierVatRegCheckController.onPageLoad(mode)
        }
    }
  }

  def navigateFromSupplierVatRegCheckPage(mode: Mode)(userAnswers: UserAnswers): Call =
    userAnswers.get(SupplierVatRegCheckPage) match {
      case Some(true) => purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(mode)
      case _ =>
        CountryCode.findCountryCode(userAnswers) match {
          case Some(country) if currencyConfig.requiresCurrencySelection(country) =>
            purchaseRoutes.RefundingCurrencyController.onPageLoad(mode)
          case _ => purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(mode)
        }
    }

  def navigateFromSupplierTaxNumberCheckPage(mode: Mode)(userAnswers: UserAnswers): Call =
    userAnswers.get(SupplierTaxNumberCheckPage) match {
      case Some(SupplierTaxNumberCheck.VatRegistrationNumber) => purchaseRoutes.SupplierVatRegistrationNumberController.onPageLoad(mode)
      case Some(SupplierTaxNumberCheck.TaxIdentifierNumber)   => purchaseRoutes.SupplierTaxIdentifierNumberController.onPageLoad(mode)
      case Some(SupplierTaxNumberCheck.Neither) =>
        if (mode == CheckMode) {
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
        } else {
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
        }
      case _ => controllers.routes.JourneyRecoveryController.onPageLoad()
    }

  def navigateFromSupplierVatRegistrationPage()(userAnswers: UserAnswers): Call = {
    if (userAnswers.get(TotalPurchaseAmountBeforeVatPage).isDefined) {
      purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
    } else {
      CountryCode.findCountryCode(userAnswers) match {
        case Some(countryCode) if currencyConfig.requiresCurrencySelection(countryCode) =>
          purchaseRoutes.RefundingCurrencyController.onPageLoad(NormalMode)
        case _ => purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      }
    }
  }

  def navigateFromSupplierTaxIdentifierNumberPage()(userAnswers: UserAnswers): Call = {
    if (userAnswers.get(TotalPurchaseAmountBeforeVatPage).isDefined) {
      purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
    } else {
      purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
    }
  }

  def navigateFromRefundingCurrencyPage(mode: Mode)(userAnswers: UserAnswers): Call =
    mode match {
      case NormalMode => purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(NormalMode)
      case CheckMode =>
        if (userAnswers.get(CurrencyChangedPage).contains(true)) {
          purchaseRoutes.TotalPurchaseAmountBeforeVatController.onPageLoad(CheckMode)
        } else {
          purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
        }
      case AmendMode =>
        val vrn = userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Invalid or missing VRN"))
        val appId = userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Invalid or missing VRN"))
        controllers.routes.IndexController.onPageLoad(vrn, appId) // TODO amend journey
    }

}

object PurchaseNavigator {

  def subCategoryPage(slug: String, mode: Mode): Call =
    Call("GET", subCategoryUrl(slug, mode))

  def subCategorySubmit(slug: String, mode: Mode): Call =
    Call("POST", subCategoryUrl(slug, mode))

  private def subCategoryUrl(slug: String, mode: Mode): String = {
    val typeUrl = purchaseRoutes.PurchaseTypeController.onPageLoad(NormalMode).url
    val base = typeUrl.take(typeUrl.lastIndexOf('/'))
    if (mode == CheckMode) s"$base/change-$slug" else s"$base/$slug"
  }
}
