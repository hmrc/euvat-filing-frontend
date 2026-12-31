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

import controllers.claim.routes as claimRoutes
import controllers.imports.routes as importRoutes
import controllers.purchase.routes as purchaseRoutes
import controllers.routes
import models.*
import models.PurchaseOrImport.{Import, Purchase}
import pages.*
import pages.bankdetails.*
import pages.claim.*
import pages.imports.*
import pages.purchase.*
import pages.supportingdocuments.{AnyDocumentsPage, BeforeYouStartSupportingDocsPage}
import play.api.mvc.Call
import queries.{JourneyAppIdQuery, JourneyVrnQuery, PurchaseImportTotalItemsQuery}

import javax.inject.{Inject, Singleton}

@Singleton
class Navigator @Inject() (
  claimNavigator: ClaimNavigator,
  purchaseNavigator: PurchaseNavigator,
  importNavigator: ImportNavigator,
  supportingDocumentsNavigator: SupportingDocumentsNavigator
) {

  def nextPage(page: Page, mode: Mode, userAnswers: UserAnswers): Call = mode match {
    case NormalMode => normalRoutes(page)(userAnswers)
    case CheckMode  => checkRoutes(page)(userAnswers)
    case AmendMode  => amendRoutes(page)(userAnswers)
  }

  private val normalRoutes: Page => UserAnswers => Call = {
    case RefundingCountryPage              => userAnswers => claimNavigator.navigateFromRefundingCountryPage(NormalMode, userAnswers)
    case RefundingLanguagePage             => userAnswers => claimNavigator.navigateFromRefundingLanguagePage(NormalMode)(userAnswers)
    case RefundPeriodPage                  => _ => claimRoutes.ContactDetailsController.onPageLoad(NormalMode)
    case ContactDetailsPage                => _ => claimRoutes.BusinessActivityController.onPageLoad(NormalMode)
    case BusinessActivityPage              => userAnswers => claimNavigator.navigateFromBusinessActivityPage(NormalMode)(userAnswers)
    case BusinessActivityTwoPage           => userAnswers => claimNavigator.navigateFromBusinessActivity2Page(NormalMode)(userAnswers)
    case BusinessActivityCodeThreePage     => _ => claimRoutes.BusinessActivityThreeController.onPageLoad()
    case CheckYourStateDetailsPage         => userAnswers => claimNavigator.navigateFromCheckYourStateDetailsPage(NormalMode)(userAnswers)
    case PurchaseOrImportPage              => userAnswers => navigateFromPurchaseOrImportPage(userAnswers)
    case PurchaseTypePage                  => userAnswers => purchaseNavigator.navigateFromPurchaseTypePage(NormalMode)(userAnswers)
    case PurchaseSubCategoryPage           => userAnswers => purchaseNavigator.navigateFromPurchaseSubCategoryPage(NormalMode, userAnswers)
    case DescribeItemsOnInvoicePage        => _ => purchaseRoutes.InvoiceTypeController.onPageLoad(NormalMode)
    case InvoiceTypePage                   => _ => purchaseRoutes.InvoiceNumberController.onPageLoad(NormalMode)
    case InvoiceNumberPage                 => userAnswers => purchaseNavigator.navigateFromInvoiceNumberPage(NormalMode)(userAnswers)
    case InvoiceDatePage                   => _ => purchaseRoutes.SuppliersNameController.onPageLoad(NormalMode)
    case SuppliersNamePage                 => _ => purchaseRoutes.SupplierAddressController.onPageLoad(NormalMode)
    case SupplierAddressPage               => userAnswers => purchaseNavigator.navigateFromSupplierAddressPage(NormalMode)(userAnswers)
    case SupplierVatRegCheckPage           => userAnswers => purchaseNavigator.navigateFromSupplierVatRegCheckPage(NormalMode)(userAnswers)
    case SupplierTaxNumberCheckPage        => userAnswers => purchaseNavigator.navigateFromSupplierTaxNumberCheckPage(NormalMode)(userAnswers)
    case SupplierVatRegistrationNumberPage => userAnswers => purchaseNavigator.navigateFromSupplierVatRegistrationPage()(userAnswers)
    case SupplierTaxIdentifierNumberPage   => userAnswers => purchaseNavigator.navigateFromSupplierTaxIdentifierNumberPage()(userAnswers)
    case RefundingCurrencyPage             => userAnswers => purchaseNavigator.navigateFromRefundingCurrencyPage(NormalMode)(userAnswers)
    case TotalPurchaseAmountBeforeVatPage  => _ => purchaseRoutes.TotalVatPaidController.onPageLoad(NormalMode)
    case TotalVatPaidPage                  => _ => purchaseRoutes.TotalVatClaimController.onPageLoad(NormalMode)
    case TotalVatClaimPage                 => _ => purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
    case ImportTypePage                    => userAnswers => importNavigator.navigateFromImportTypePage(NormalMode)(userAnswers)
    case ImportSubCodePage                 => userAnswers => importNavigator.navigateFromImportSubCodePage(NormalMode)(userAnswers)
    case ImportSubCategoryPage             => userAnswers => importNavigator.navigateFromImportSubCategoryPage(NormalMode)(userAnswers)
    case DescribeItemsOnImportDocPage      => _ => importRoutes.SadReferenceCheckController.onPageLoad(NormalMode)
    case SadReferenceCheckPage             => userAnswers => importNavigator.navigateFromSadReferenceCheckPage(NormalMode)(userAnswers)
    case SadReferenceNumberPage            => _ => importRoutes.ImportDateController.onPageLoad(NormalMode)
    case ImportDetailsInfoPage             => _ => importRoutes.ImportDateController.onPageLoad(NormalMode)
    case ImportDatePage                    => _ => importRoutes.ImportSuppliersNameController.onPageLoad(NormalMode)
    case ImportSuppliersNamePage           => _ => importRoutes.ImportSupplierAddressController.onPageLoad(NormalMode)
    case ImportSupplierAddressPage         => userAnswers => importNavigator.navigateFromSupplierAddressPage(NormalMode)(userAnswers)
    case ImportCurrencyPage                => userAnswers => importNavigator.navigateFromImportCurrencyPage(NormalMode)(userAnswers)
    case TotalAmountWithoutVatPage         => userAnswers => importNavigator.navigateFromTotalAmountWithoutVatPage(NormalMode)(userAnswers)
    case TotalVatPaidImportPage            => userAnswers => importNavigator.navigateFromTotalVatPaidImportPage(NormalMode)(userAnswers)
    case ImportTotalVatClaimPage           => userAnswers => importNavigator.navigateFromImportTotalVatClaimPage(NormalMode)(userAnswers)
    case BeforeYouStartSupportingDocsPage  => _ => supportingDocumentsNavigator.navigateFromBeforeYouStartPage()
    case AnyDocumentsPage                  => userAnswers => supportingDocumentsNavigator.navigateFromAnyDocumentsPage(userAnswers)
    case RemoveFilePage                    => _ => supportingDocumentsNavigator.navigateFromRemoveFilePage()
    case RemoveItemPage                    => userAnswers => navigateFromRemoveItemPage(userAnswers)
    case AccountHolderPage                 => _ => controllers.bankdetails.routes.BankDetailsController.onPageLoad(NormalMode)
    case BankDetailsPage                   => _ => controllers.bankdetails.routes.CheckYourBankDetailsController.onPageLoad()
    case SubmitClaimDeclarationPage        => _ => routes.SubmitClaimSuccessfulController.onPageLoad
    case _ =>
      userAnswers =>
        routes.IndexController
          .onPageLoad(
            userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Missing or invalid Vrn")),
            userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Missing or invalid appId"))
          )
  }

  private val checkRoutes: Page => UserAnswers => Call = {
    case RefundingCountryPage              => userAnswers => claimNavigator.navigateFromRefundingCountryPage(CheckMode, userAnswers)
    case RefundingLanguagePage             => userAnswers => claimNavigator.navigateFromRefundingLanguagePage(CheckMode)(userAnswers)
    case RefundPeriodPage                  => _ => claimRoutes.CheckYourClaimDetailsController.onPageLoad()
    case ContactDetailsPage                => _ => claimRoutes.CheckYourClaimDetailsController.onPageLoad()
    case BusinessActivityPage              => userAnswers => claimNavigator.navigateFromBusinessActivityPage(CheckMode)(userAnswers)
    case BusinessActivityTwoPage           => userAnswers => claimNavigator.navigateFromBusinessActivity2Page(CheckMode)(userAnswers)
    case BusinessActivityCodeThreePage     => _ => claimRoutes.BusinessActivityThreeController.onPageLoad()
    case CheckYourStateDetailsPage         => userAnswers => claimNavigator.navigateFromCheckYourStateDetailsPage(CheckMode)(userAnswers)
    case PurchaseTypePage                  => userAnswers => purchaseNavigator.navigateFromPurchaseTypePage(CheckMode)(userAnswers)
    case PurchaseSubCategoryPage           => userAnswers => purchaseNavigator.navigateFromPurchaseSubCategoryPage(CheckMode, userAnswers)
    case DescribeItemsOnInvoicePage        => _ => purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
    case InvoiceTypePage                   => _ => purchaseRoutes.InvoiceNumberController.onPageLoad(CheckMode)
    case InvoiceNumberPage                 => userAnswers => purchaseNavigator.navigateFromInvoiceNumberPage(CheckMode)(userAnswers)
    case InvoiceDatePage                   => _ => purchaseRoutes.SuppliersNameController.onPageLoad(CheckMode)
    case SuppliersNamePage                 => _ => purchaseRoutes.SupplierAddressController.onPageLoad(CheckMode)
    case SupplierAddressPage               => userAnswers => purchaseNavigator.navigateFromSupplierAddressPage(CheckMode)(userAnswers)
    case SupplierVatRegCheckPage           => userAnswers => purchaseNavigator.navigateFromSupplierVatRegCheckPage(CheckMode)(userAnswers)
    case SupplierTaxNumberCheckPage        => userAnswers => purchaseNavigator.navigateFromSupplierTaxNumberCheckPage(CheckMode)(userAnswers)
    case SupplierVatRegistrationNumberPage => userAnswers => purchaseNavigator.navigateFromSupplierVatRegistrationPage()(userAnswers)
    case SupplierTaxIdentifierNumberPage   => userAnswers => purchaseNavigator.navigateFromSupplierTaxIdentifierNumberPage()(userAnswers)
    case RefundingCurrencyPage             => userAnswers => purchaseNavigator.navigateFromRefundingCurrencyPage(CheckMode)(userAnswers)
    case TotalPurchaseAmountBeforeVatPage  => _ => purchaseRoutes.TotalVatPaidController.onPageLoad(CheckMode)
    case TotalVatPaidPage                  => _ => purchaseRoutes.TotalVatClaimController.onPageLoad(CheckMode)
    case TotalVatClaimPage                 => _ => purchaseRoutes.CheckYourPurchaseDetailsController.onPageLoad()
    case ImportTypePage                    => userAnswers => importNavigator.navigateFromImportTypePage(CheckMode)(userAnswers)
    case ImportSubCodePage                 => userAnswers => importNavigator.navigateFromImportSubCodePage(CheckMode)(userAnswers)
    case ImportSubCategoryPage             => userAnswers => importNavigator.navigateFromImportSubCategoryPage(CheckMode)(userAnswers)
    case DescribeItemsOnImportDocPage      => _ => importRoutes.CheckYourImportDetailsController.onPageLoad()
    case SadReferenceCheckPage             => userAnswers => importNavigator.navigateFromSadReferenceCheckPage(CheckMode)(userAnswers)
    case SadReferenceNumberPage            => _ => importRoutes.CheckYourImportDetailsController.onPageLoad()
    case ImportDetailsInfoPage             => _ => importRoutes.CheckYourImportDetailsController.onPageLoad()
    case ImportDatePage                    => _ => importRoutes.CheckYourImportDetailsController.onPageLoad()
    case ImportSuppliersNamePage           => _ => importRoutes.CheckYourImportDetailsController.onPageLoad()
    case ImportSupplierAddressPage         => userAnswers => importNavigator.navigateFromSupplierAddressPage(CheckMode)(userAnswers)
    case ImportCurrencyPage                => userAnswers => importNavigator.navigateFromImportCurrencyPage(CheckMode)(userAnswers)
    case TotalAmountWithoutVatPage         => userAnswers => importNavigator.navigateFromTotalAmountWithoutVatPage(CheckMode)(userAnswers)
    case TotalVatPaidImportPage            => userAnswers => importNavigator.navigateFromTotalVatPaidImportPage(CheckMode)(userAnswers)
    case ImportTotalVatClaimPage           => userAnswers => importNavigator.navigateFromImportTotalVatClaimPage(CheckMode)(userAnswers)
    case AccountHolderPage                 => _ => controllers.bankdetails.routes.BankDetailsController.onPageLoad(CheckMode)
    case BankDetailsPage                   => _ => controllers.bankdetails.routes.CheckYourBankDetailsController.onPageLoad()
    case SubmitClaimDeclarationPage        => _ => routes.JourneyRecoveryController.onPageLoad()
    case _ =>
      userAnswers =>
        routes.IndexController
          .onPageLoad(
            userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Missing or invalid Vrn")),
            userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Missing or invalid appId"))
          )
  }

  private val amendRoutes: Page => UserAnswers => Call = {
    // TODO RA10.1: default to the amend summary page once built
    _ => userAnswers =>
      val vrn = userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Invalid or missing VRN"))
      val appId = userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Invalid or missing VRN"))
      controllers.routes.IndexController.onPageLoad(vrn, appId)
  }

  private def navigateFromPurchaseOrImportPage(userAnswers: UserAnswers): Call =
    userAnswers.get(PurchaseOrImportPage) match {
      case Some(Purchase) => purchaseRoutes.PurchaseTypeController.onPageLoad(NormalMode)
      case Some(Import)   => importRoutes.ImportTypeController.onPageLoad(NormalMode)
      case None           => controllers.routes.JourneyRecoveryController.onPageLoad()
    }

  private def navigateFromRemoveItemPage(userAnswers: UserAnswers): Call =
    (userAnswers.get(RemoveItemPage), userAnswers.get(PurchaseImportTotalItemsQuery)) match {
      case (Some(true), Some(1)) => routes.TaskListDashboardController.onPageLoad()
      case (Some(_), _)          => routes.PurchaseImportSummaryController.onPageLoad(NormalMode)
      case _                     => routes.JourneyRecoveryController.onPageLoad()
    }

}
