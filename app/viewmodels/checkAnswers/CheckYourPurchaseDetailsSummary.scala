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
import controllers.purchase.routes
import models.{CheckMode, InvoiceType, PurchaseOrImportSubCategoryType, PurchaseOrImportType, SupplierTaxNumberCheck, UserAnswers}
import navigation.PurchaseNavigator
import pages.claim.*
import pages.purchase.*
import play.api.i18n.{Lang, Messages}
import play.api.mvc.RequestHeader
import utils.ConfigPurchaseOrImportMapping

object CheckYourPurchaseDetailsSummary {
  type Row = (String, Option[String], Seq[(String, String, String)])

  private def actionButton(url: String, changeHiddenText: String, viewOnly: Boolean) = {
    if (viewOnly) {
      Seq.empty
    } else {
      Seq((url, "site.change", changeHiddenText))
    }
  }

  private def rowPurchaseType(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(PurchaseTypePage).map { pt =>
      val value = messages(s"purchaseType.${pt.toString}")
      val url = routes.PurchaseTypeController.onPageLoad(CheckMode).url

      (
        messages("purchaseType.checkYourAnswersLabel"),
        Some(value),
        actionButton(url, "purchaseType.change.hidden", viewOnly)
      )
    }

  private def rowPurchaseSubTypeLabel(answers: UserAnswers, config: ConfigPurchaseOrImportMapping, viewOnly: Boolean = false)(implicit
    messages: Messages
  ): Option[Row] = {
    answers.get(PurchaseTypePage) match {
      case None => None
      case Some(pt) =>
        val parentKey = pt.toString

        val countryOpt =
          answers
            .get(RefundingCountryPage)
            .orElse {
              answers
                .get(RefundingCountryNamePage)
                .map(_.split(",", 2).last.trim)
            }

        val hasSubcodes = countryOpt
          .flatMap { c =>
            try Some(config.subcodesFor(c, parentKey).nonEmpty)
            catch {
              case _: Throwable => None
            }
          }
          .getOrElse(true)

        if (!hasSubcodes) {
          None
        } else {
          answers.get(PurchaseSubTypePage) match {
            case Some(v) if v.split("\\.").lastOption.contains("99") =>
              val singleBypass = countryOpt.flatMap { c =>
                try {
                  val opts = config.subcodesFor(c, parentKey)
                  if (opts.nonEmpty && opts.size == 1) Some(opts.head._1) else None
                } catch {
                  case _: Throwable => None
                }
              }

              singleBypass match {
                case Some(singleCode) if singleCode.split("\\.").lastOption.contains("99") => None
                case _                                                                     => renderSubTypeRow(answers, pt, viewOnly)
              }

            case _ => answers.get(PurchaseTypePage).flatMap(renderSubTypeRow(answers, _, viewOnly))
          }
        }
    }
  }

  private def renderSubTypeRow(answers: UserAnswers, pt: models.PurchaseOrImportType, viewOnly: Boolean = false)(implicit
    messages: Messages
  ): Option[Row] = {
    val parentSlug = PurchaseOrImportType.urlSlugForPurchaseImportType(pt)
    val msgKey = s"purchase.subType.$parentSlug"
    val keyLabel = if (messages.isDefinedAt(msgKey)) messages(msgKey) else parentSlug.replace('-', ' ').capitalize

    val valueOpt: Option[String] = answers.get(PurchaseSubTypeLabelPage)
    val displayValueOpt: Option[String] = answers
      .get(PurchaseSubTypeLabelPage)

    val changeUrl = routes.PurchaseSubTypeController.onPageLoad(parentSlug, CheckMode).url

    Some((keyLabel, displayValueOpt, actionButton(changeUrl, "purchase.subType.change.hidden", viewOnly)))
  }

  private def rowPurchaseSubCategoryLabel(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    for {
      pt    <- answers.get(PurchaseTypePage)
      code  <- answers.get(PurchaseSubCategoryPage)
      label <- answers.get(PurchaseSubCategoryLabelPage)
    } yield {
      val parentKey = pt.toString

      val slugOpt = PurchaseOrImportSubCategoryType.subCategoryPageSlugFor(parentKey, code)
      val slug = slugOpt.getOrElse(PurchaseOrImportSubCategoryType.pathFor(parentKey, code))
      val msgKey = s"purchase.subCategory.$slug"
      val keyLabel = if (messages.isDefinedAt(msgKey)) messages(msgKey) else slug.replace('-', ' ').capitalize
      val actions = if (viewOnly) {
        Seq.empty
      } else {
        slugOpt
          .map(subCategorySlug =>
            Seq((PurchaseNavigator.subCategoryPage(subCategorySlug, CheckMode).url, "site.change", "purchase.subCategory.change.hidden"))
          )
          .getOrElse(Seq.empty)
      }

      (keyLabel, Some(label), actions)
    }

  private def rowInvoiceType(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(InvoiceTypePage).map { it =>
      val url = routes.InvoiceTypeController.onPageLoad(CheckMode).url
      val parts = it.toString.split("\\s+").toSeq.filter(_.nonEmpty)
      val keySuffix = parts.headOption
        .map { first =>
          first + parts.drop(1).map(_.capitalize).mkString("")
        }
        .getOrElse(it.toString)

      val display = if (messages.isDefinedAt(s"invoiceType.$keySuffix")) {
        messages(s"invoiceType.$keySuffix")
      } else {
        parts.map(_.capitalize).mkString(" ")
      }

      (messages("invoiceType.checkYourAnswersLabel"), Some(display), actionButton(url, "invoiceType.change.hidden", viewOnly))
    }

  private def rowInvoiceNumber(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(InvoiceNumberPage).map { num =>
      val url = routes.InvoiceNumberController.onPageLoad(CheckMode).url
      (messages("invoiceNumber.checkYourAnswersLabel"), Some(num), actionButton(url, "invoiceNumber.change.hidden", viewOnly))
    }

  private def rowInvoiceDate(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(InvoiceDatePage).map { date =>
      val url = routes.InvoiceDateController.onPageLoad(CheckMode).url
      implicit val lang: Lang = messages.lang
      (messages("invoiceDate.checkYourAnswersLabel"),
       Some(date.format(utils.DateTimeFormats.dateTimeFormat())),
       actionButton(url, "invoiceDate.change.hidden", viewOnly)
      )
    }

  private def rowDescribeItems(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(DescribeItemsOnInvoicePage).map { desc =>
      val url = routes.DescribeItemsOnInvoiceController.onPageLoad(CheckMode).url
      val display = if (desc == null || desc.trim.isEmpty) messages("site.notProvided") else desc
      (messages("describeItemsOnInvoice.checkYourAnswersLabel"), Some(display), actionButton(url, "describeItemsOnInvoice.change.hidden", viewOnly))
    }

  private def rowSupplierName(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(SuppliersNamePage).map { name =>
      val url = routes.SuppliersNameController.onPageLoad(CheckMode).url
      (messages("suppliersName.checkYourAnswersLabel"), Some(name), actionButton(url, "suppliersName.change.hidden", viewOnly))
    }

  private def rowSupplierAddress(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(SupplierAddressPage).map { addr =>
      val url = routes.SupplierAddressController.onPageLoad(CheckMode).url
      val lines = Seq(Some(addr.line1), addr.line2, addr.line3).flatten.mkString("<br>")
      (messages("supplierAddress.checkYourAnswersLabel"), Some(lines), actionButton(url, "supplierAddress.change.hidden", viewOnly))
    }

  private def rowSupplierVatRegCheck(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    Option.when(
      !answers.get(RefundingCountryPage).exists(_.equalsIgnoreCase("DE")) &&
        answers.get(InvoiceTypePage).contains(InvoiceType.SimplifiedInvoice)
    ) {
      val displayedValue =
        if (answers.get(SupplierVatRegistrationNumberPage).exists(_.trim.nonEmpty)) true
        else answers.get(SupplierVatRegCheckPage).getOrElse(false)

      val url = routes.SupplierVatRegCheckController.onPageLoad(CheckMode).url
      (messages("supplierVatRegCheck.checkYourAnswersLabel"),
       Some(if (displayedValue) messages("site.yes") else messages("site.no")),
       actionButton(url, "supplierVatRegCheck.change.hidden", viewOnly)
      )
    }

  private def rowSupplierVatRegNumber(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(SupplierVatRegistrationNumberPage).map { num =>
      val url = routes.SupplierVatRegistrationNumberController.onPageLoad(CheckMode).url
      (messages("supplierVatRegistrationNumber.checkYourAnswersLabel"),
       Some(num),
       actionButton(url, "supplierVatRegistrationNumber.change.hidden", viewOnly)
      )
    }

  private def rowSupplierTaxIdentifierNumber(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(SupplierTaxIdentifierNumberPage).map { num =>
      val url = routes.SupplierTaxIdentifierNumberController.onPageLoad(CheckMode).url
      (messages("supplierTaxIdentifierNumber.checkYourAnswersLabel"),
       Some(num),
       actionButton(url, "supplierTaxIdentifierNumber.change.hidden", viewOnly)
      )
    }

  private def rowCurrency(displayName: Option[String], viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    displayName.map { name =>
      val url = routes.RefundingCurrencyController.onPageLoad(CheckMode).url
      (messages("checkYourPurchaseDetails.refundingCurrency.label"),
       Some(name),
       actionButton(url, "checkYourPurchaseDetails.refundingCurrency.change.hidden", viewOnly)
      )
    }

  private def rowAmountBeforeVat(answers: UserAnswers, maybeSymbol: Option[String], viewOnly: Boolean = false)(implicit
    messages: Messages
  ): Option[Row] =
    answers.get(TotalPurchaseAmountBeforeVatPage).map { amt =>
      val url = routes.TotalPurchaseAmountBeforeVatController.onPageLoad(CheckMode).url
      val formattedNumber = amountFormat(amt)
      val display = maybeSymbol.map(_ + formattedNumber).getOrElse(formattedNumber)
      (messages("totalAmountWithoutVat.checkYourAnswersLabel"), Some(display), actionButton(url, "totalAmountWithoutVat.change.hidden", viewOnly))
    }

  private def rowVatPaid(answers: UserAnswers, maybeSymbol: Option[String], viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(TotalVatPaidPage).map { amt =>
      val url = routes.TotalVatPaidController.onPageLoad(CheckMode).url
      val formattedNumber = amountFormat(amt)
      val display = maybeSymbol.map(_ + formattedNumber).getOrElse(formattedNumber)
      (messages("totalVatPaid.checkYourAnswersLabel"), Some(display), actionButton(url, "totalVatPaid.change.hidden", viewOnly))
    }

  private def rowVatClaim(answers: UserAnswers, maybeSymbol: Option[String], viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers.get(TotalVatClaimPage).map { amt =>
      val url = routes.TotalVatClaimController.onPageLoad(CheckMode).url
      val formattedNumber = amountFormat(amt)
      val display = maybeSymbol.map(_ + formattedNumber).getOrElse(formattedNumber)
      (messages("totalVatClaim.checkYourAnswersLabel"), Some(display), actionButton(url, "totalAmountWithoutVat.change.hidden", viewOnly))
    }

  private def rowSupplierTaxNumbers(answers: UserAnswers, viewOnly: Boolean = false)(implicit messages: Messages): Option[Row] =
    answers
      .get(SupplierVatRegistrationNumberPage)
      .map { _num =>
        val url = routes.SupplierTaxNumberCheckController.onPageLoad(CheckMode).url
        (messages("supplierTaxNumberCheck.checkYourAnswersLabel"),
         Some(messages("supplierVatRegistrationNumber.checkYourAnswersLabel")),
         actionButton(url, "supplierVatRegistrationNumber.change.hidden", viewOnly)
        )
      }
      .orElse(
        answers.get(SupplierTaxIdentifierNumberPage).map { _num =>
          val url = routes.SupplierTaxNumberCheckController.onPageLoad(CheckMode).url
          (messages("supplierTaxNumberCheck.checkYourAnswersLabel"),
           Some(messages("supplierTaxIdentifierNumber.checkYourAnswersLabel")),
           actionButton(url, "supplierTaxIdentifierNumber.change.hidden", viewOnly)
          )
        }
      )
      .orElse(
        answers.get(SupplierTaxNumberCheckPage) match {
          case Some(SupplierTaxNumberCheck.Neither) =>
            Some(
              (messages("supplierTaxNumberCheck.checkYourAnswersLabel"),
               Some(messages("site.notProvided")),
               actionButton(routes.SupplierTaxNumberCheckController.onPageLoad(CheckMode).url, "supplierTaxNumberCheck.change.hidden", viewOnly)
              )
            )
          case _ => None
        }
      )

  def sections(answers: UserAnswers,
               maybeCurrencyDisplayName: Option[String],
               maybeCurrencySymbol: Option[String],
               config: ConfigPurchaseOrImportMapping,
               showCurrencyRow: Boolean,
               viewOnly: Boolean = false
              )(implicit messages: Messages, request: RequestHeader): Seq[(String, Seq[Row])] = {
    val purchaseCategoryRows =
      Seq(
        rowPurchaseType(answers, viewOnly),
        rowPurchaseSubTypeLabel(answers, config, viewOnly),
        rowPurchaseSubCategoryLabel(answers, viewOnly),
        rowDescribeItems(answers, viewOnly)
      ).flatten

    val invoiceRows = Seq(rowInvoiceType(answers, viewOnly), rowInvoiceNumber(answers, viewOnly), rowInvoiceDate(answers, viewOnly)).flatten
    val isGermany = answers.get(RefundingCountryPage).contains("DE")

    val supplierRows = (
      Seq(rowSupplierName(answers, viewOnly), rowSupplierAddress(answers, viewOnly)) ++
        (if (isGermany) {
           Seq(rowSupplierTaxNumbers(answers, viewOnly),
               rowSupplierVatRegNumber(answers, viewOnly),
               rowSupplierTaxIdentifierNumber(answers, viewOnly)
              )
         } else { Seq(rowSupplierVatRegCheck(answers, viewOnly), rowSupplierVatRegNumber(answers, viewOnly)) })
    ).flatten

    val amountsRows = Seq(
      if (showCurrencyRow) rowCurrency(maybeCurrencyDisplayName, viewOnly) else None,
      rowAmountBeforeVat(answers, maybeCurrencySymbol, viewOnly),
      rowVatPaid(answers, maybeCurrencySymbol, viewOnly),
      rowVatClaim(answers, maybeCurrencySymbol, viewOnly)
    ).flatten

    Seq(
      ("purchase.checkYourPurchase.purchaseCategory", purchaseCategoryRows),
      ("purchase.checkYourPurchase.invoiceDetails", invoiceRows),
      ("purchase.checkYourPurchase.supplierDetails", supplierRows),
      ("purchase.checkYourPurchase.purchaseAmounts", amountsRows)
    )
  }

}
