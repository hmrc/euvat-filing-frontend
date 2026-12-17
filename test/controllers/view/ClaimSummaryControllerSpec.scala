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
import config.{FrontendAppConfig, InternationalCurrencyProvider}
import models.ApplicationDetails
import models.responses.ApplicationDetailsResponse
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{verify, when}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.http.UpstreamErrorResponse
import viewmodels.view.ClaimSummaryViewModel
import views.html.ClaimSummaryView

import java.time.LocalDateTime
import scala.concurrent.Future

class ClaimSummaryControllerSpec extends SpecBase {

  private val applicationId = 123L
  private lazy val claimSummaryRoute = routes.ClaimSummaryController.onPageLoad(applicationId).url

  private val details = ApplicationDetails(
    applicationId              = applicationId,
    applicationNumber          = Some("XI0000000001437940"),
    applicationLanguage        = Some("en"),
    refundingCountryCode       = Some("EE"),
    applicationVersion         = None,
    periodStartDate            = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
    periodEndDate              = Some(LocalDateTime.of(2025, 9, 30, 0, 0)),
    applicantVatRegNumber      = None,
    applicantEmailAddress      = Some("test@email.com"),
    applicantTelephoneNumber   = None,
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
    businessActivityCode2      = None,
    businessActivityCode3      = None,
    messageId                  = None,
    correlationId              = None,
    cipherText                 = None,
    encryptionStatus           = None,
    updateSeqNumber            = 1,
    applicationStatus          = None,
    submissionStatus           = None
  )

  "ClaimSummaryController" - {

    "must return OK and the correct view when application details are returned" in {
      when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
        .thenReturn(Future.successful(ApplicationDetailsResponse(List(details))))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, claimSummaryRoute)
        val result = route(application, request).value

        val view = application.injector.instanceOf[ClaimSummaryView]
        val config = application.injector.instanceOf[FrontendAppConfig]
        val currencies = application.injector.instanceOf[InternationalCurrencyProvider].currencies
        val msgs = messages(application)
        val viewModel = ClaimSummaryViewModel(details, currencies, config)(msgs)

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(viewModel)(request, msgs).toString
      }
    }

    "must call the service with the applicationId from the URL" in {
      when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
        .thenReturn(Future.successful(ApplicationDetailsResponse(List(details))))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val result = route(application, FakeRequest(GET, claimSummaryRoute)).value
        status(result) mustEqual OK
        verify(mockEuVatRefundsService).getApplicationDetails(eqTo(applicationId))(any())
      }
    }

    "must redirect to Journey Recovery when no application details are returned" in {
      when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
        .thenReturn(Future.successful(ApplicationDetailsResponse(List.empty)))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val result = route(application, FakeRequest(GET, claimSummaryRoute)).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery when the service call fails" in {
      when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
        .thenReturn(Future.failed(UpstreamErrorResponse("error", INTERNAL_SERVER_ERROR)))

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val result = route(application, FakeRequest(GET, claimSummaryRoute)).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }
  }
}
