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

package controllers

import base.SpecBase
import config.FrontendAppConfig
import forms.PurchaseImportSummaryFormProvider
import models.{AmendMode, NormalMode, PurchaseImport}
import models.responses.{ApplicationResponse, PurchaseImportListResponse}
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import pages.PurchaseImportSummaryPage
import play.api.data.Form
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import queries.{ClaimApplicationResponseQuery, PurchaseImportTotalItemsQuery}
import repositories.SessionRepository

import scala.concurrent.Future

class PurchaseImportSummaryControllerSpec extends SpecBase {
  val formProvider = new PurchaseImportSummaryFormProvider()
  val form: Form[Boolean] = formProvider()

  "PurchaseImportSummary Controller" - {
    val purchaseImportResponse = PurchaseImportListResponse(
      totalItems     = 2,
      totalVatClaims = BigDecimal(334),
      purchaseImportList = List(
        PurchaseImport(
          itemNumber                  = 123,
          itemType                    = "P",
          goodsDescriptionCategory    = "1",
          goodsDescriptionSubCategory = Some("1.2.3"),
          currencyCode                = Some("EU"),
          taxableAmount               = BigDecimal(300),
          vatAmount                   = BigDecimal(200),
          deductibleVatAmount         = BigDecimal(100)
        ),
        PurchaseImport(
          itemNumber                  = 456,
          itemType                    = "I",
          goodsDescriptionCategory    = "7",
          goodsDescriptionSubCategory = Some("7.9"),
          currencyCode                = Some("EU"),
          taxableAmount               = BigDecimal(456),
          vatAmount                   = BigDecimal(345),
          deductibleVatAmount         = BigDecimal(234)
        )
      )
    )

    "return OK on page load" in {
      val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(purchaseImportResponse))

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(GET, routes.PurchaseImportSummaryController.onPageLoad(NormalMode).url)
        val result = route(application, request).value
        status(result) mustEqual OK
        contentAsString(result) must include(routes.RemoveItemController.onPageLoad("P", 123).url)
        contentAsString(result) must include(routes.RemoveItemController.onPageLoad("I", 456).url)
        val savedAnswers = org.mockito.ArgumentCaptor.forClass(classOf[models.UserAnswers])
        org.mockito.Mockito.verify(mockSessionRepository).set(savedAnswers.capture())
        savedAnswers.getValue.get(PurchaseImportTotalItemsQuery) mustEqual Some(2)
      }
    }

    "link the Change action of a saved import and purchase to its change your answers page" in {
      val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(purchaseImportResponse))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, routes.PurchaseImportSummaryController.onPageLoad(NormalMode).url)).value
        val document = Jsoup.parse(contentAsString(result))

        status(result) mustEqual OK
        document
          .select(s"a[href='${controllers.imports.routes.CheckYourImportDetailsController.changeYourAnswers(111, 456, NormalMode).url}']")
          .size() mustBe 1
        document
          .select(s"a[href='${controllers.purchase.routes.CheckYourPurchaseDetailsController.changeYourAnswers(111, 123, NormalMode).url}']")
          .size() mustBe 1
      }
    }

    "redirect to PurchaseOrImportController when user selects yes" in {
      when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))
      val userAnswers = emptyUserAnswers.set(PurchaseImportSummaryPage, true).success.value
      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(POST, routes.PurchaseImportSummaryController.onSubmit.url).withFormUrlEncodedBody(
          "value" -> "true"
        )
        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.PurchaseOrImportController.onPageLoad.url
      }
    }

    "redirect to TaskListDashboardController when user selects no for all completed items" in {
      val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(purchaseImportResponse))
      when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))
      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(POST, routes.PurchaseImportSummaryController.onSubmit.url).withFormUrlEncodedBody(
          "value" -> "false"
        )
        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.TaskListDashboardController.onPageLoad().url
      }
    }

    "redirect to TaskListDashboardController when user selects no for incomplete items" in {
      val purchaseimpResponse = PurchaseImportListResponse(
        totalItems     = 2,
        totalVatClaims = BigDecimal(100),
        purchaseImportList = List(
          PurchaseImport(
            itemNumber                  = 123,
            itemType                    = "P",
            goodsDescriptionCategory    = "1",
            goodsDescriptionSubCategory = Some("1.2.3"),
            currencyCode                = Some("EU"),
            taxableAmount               = BigDecimal(300),
            vatAmount                   = BigDecimal(200),
            deductibleVatAmount         = BigDecimal(100)
          ),
          PurchaseImport(
            itemNumber                  = 456,
            itemType                    = "I",
            goodsDescriptionCategory    = "7",
            goodsDescriptionSubCategory = None,
            currencyCode                = None,
            taxableAmount               = 0,
            vatAmount                   = 0,
            deductibleVatAmount         = 0
          )
        )
      )
      val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any()))
        .thenReturn(Future.successful(purchaseimpResponse))
      when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))
      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
        .build()

      running(application) {
        val request = FakeRequest(POST, routes.PurchaseImportSummaryController.onSubmit.url).withFormUrlEncodedBody(
          "value" -> "false"
        )
        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.TaskListDashboardController.onPageLoad().url

      }
    }

    "return BAD_REQUEST when no answer is submitted" in {
      val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value

      val summaryResponse = PurchaseImportListResponse(
        purchaseImportList = List.empty,
        totalItems         = 0,
        totalVatClaims     = java.math.BigDecimal.ZERO
      )

      when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(summaryResponse))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(POST, routes.PurchaseImportSummaryController.onSubmit.url).withFormUrlEncodedBody()

        val result = route(application, request).value
        status(result) mustEqual BAD_REQUEST
      }
    }

    "in AmendMode" - {

      "must use the amend url" in {
        routes.PurchaseImportSummaryController.onPageLoad(AmendMode).url must endWith("/amend/purchases-imports")
      }

      "return OK with Change links, no Remove links, no radios and a Continue link" in {
        val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value
        when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(purchaseImportResponse))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
          .build()

        running(application) {
          val config = application.injector.instanceOf[FrontendAppConfig]
          val result = route(application, FakeRequest(GET, routes.PurchaseImportSummaryController.onPageLoad(AmendMode).url)).value
          val document = Jsoup.parse(contentAsString(result))

          status(result) mustEqual OK

          document
            .select(s"a[href='${controllers.purchase.routes.CheckYourPurchaseDetailsController.changeYourAnswers(111, 123, AmendMode).url}']")
            .size() mustBe 1
          document
            .select(s"a[href='${controllers.imports.routes.CheckYourImportDetailsController.changeYourAnswers(111, 456, AmendMode).url}']")
            .size() mustBe 1

          contentAsString(result) must not include routes.RemoveItemController.onPageLoad("P", 123).url
          contentAsString(result) must not include routes.RemoveItemController.onPageLoad("I", 456).url

          document.select("input[name=value]").size() mustBe 0
          document.select("form").size() mustBe 0

          document.select(s"a[href='${config.claimDashboardUrl}']").size() mustBe 1
        }
      }

      "redirect to JourneyRecovery when getPurchaseImportList fails" in {
        val userAnswers = emptyUserAnswers.set(ClaimApplicationResponseQuery, ApplicationResponse(111, "App1", 1)).success.value
        when(mockEuVatRefundsService.getPurchaseImportList(any())(any()))
          .thenReturn(Future.failed(new RuntimeException("F3.9 failed")))

        val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

        running(application) {
          val result = route(application, FakeRequest(GET, routes.PurchaseImportSummaryController.onPageLoad(AmendMode).url)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "redirect to JourneyRecovery when there is no application id in session" in {
        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val result = route(application, FakeRequest(GET, routes.PurchaseImportSummaryController.onPageLoad(AmendMode).url)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }
  }
}
