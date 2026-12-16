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

package controllers.view

import base.SpecBase
import models.PurchaseImport
import models.requests.PurchaseImportListRequest
import models.responses.PurchaseImportListResponse
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{verify, when}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.http.UpstreamErrorResponse
import utils.{CurrencyConfig, CurrencyResolver}
import viewmodels.view.ViewPurchaseImportListSummary
import views.html.purchasesOrImports.PurchaseImportSummaryView

import scala.concurrent.Future

class ViewPurchasesImportsControllerSpec extends SpecBase {

  private val applicationId = 123L
  private lazy val route_ = routes.ViewPurchasesImportsController.onPageLoad(applicationId).url

  private val item = PurchaseImport(
    itemNumber                  = 1,
    itemType                    = "P",
    goodsDescriptionCategory    = "1",
    goodsDescriptionSubCategory = None,
    currencyCode                = Some("EUR"),
    taxableAmount               = 333,
    vatAmount                   = 222,
    deductibleVatAmount         = 53
  )

  private val response = PurchaseImportListResponse(totalItems = 1, purchaseImportList = List(item), totalVatClaims = BigDecimal(53))

  "ViewPurchasesImportsController" - {

    "must return OK and the correct view" in {
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(response))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, route_)
        val result = route(application, request).value

        val view = application.injector.instanceOf[PurchaseImportSummaryView]
        val currencyConfig = application.injector.instanceOf[CurrencyConfig].currencyConfig
        val msgs = messages(application)
        val symbol = CurrencyResolver.symbolForTotal(response.purchaseImportList, currencyConfig)
        val rows = ViewPurchaseImportListSummary.rows(response.purchaseImportList, currencyConfig)(msgs)

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(
          form           = None,
          summaryList    = rows,
          totalItems     = 1,
          totalVatClaim  = BigDecimal(53),
          currencySymbol = symbol,
          backLinkUrl    = Some(controllers.view.routes.ClaimSummaryController.onPageLoad(applicationId).url)
        )(request, msgs).toString
      }
    }

    "must call F3.9 with the applicationId from the URL" in {
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any())).thenReturn(Future.successful(response))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        status(route(application, FakeRequest(GET, route_)).value) mustEqual OK
        verify(mockEuVatRefundsService).getPurchaseImportList(eqTo(PurchaseImportListRequest(applicationId)))(any())
      }
    }

    "must redirect to Journey Recovery when F3.9 fails" in {
      when(mockEuVatRefundsService.getPurchaseImportList(any())(any()))
        .thenReturn(Future.failed(UpstreamErrorResponse("error", INTERNAL_SERVER_ERROR)))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val result = route(application, FakeRequest(GET, route_)).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }
  }
}
