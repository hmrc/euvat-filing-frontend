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
import models.responses.{ApplicationResponse, SubmissionDateTimeResponse}
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers.{any, eq as mockitoEq}
import org.mockito.Mockito.{verify, when}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import queries.ClaimApplicationResponseQuery
import uk.gov.hmrc.http.HeaderCarrier

import java.time.LocalDateTime
import scala.concurrent.Future

class SubmitClaimSuccessfulControllerSpec extends SpecBase {

  private val applicationId = 111L
  private val applicationNumber = "XI0000000001487947"

  private val userAnswers = emptyUserAnswers
    .set(ClaimApplicationResponseQuery, ApplicationResponse(applicationId, applicationNumber, 1))
    .success
    .value

  "SubmitClaimSuccessfulController" - {
    "renders the successful submission confirmation with the reference and backend submission time" in {
      when(mockEuVatRefundsService.getSubmissionDateTime(mockitoEq(applicationId))(any[HeaderCarrier]()))
        .thenReturn(Future.successful(SubmissionDateTimeResponse(LocalDateTime.of(2026, 10, 14, 9, 30))))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, routes.SubmitClaimSuccessfulController.onPageLoad.url)).value
        val document = Jsoup.parse(contentAsString(result))

        status(result) mustBe OK
        document.title() must include("Claim submitted")
        document.select(".govuk-panel__title").text() mustBe "Claim submitted"
        document.select(".app-wrap-text").text() mustBe applicationNumber
        document.text() must include("You submitted your claim at 9:30am GMT on 14 October 2026.")
        document.text() must include("The refunding country will email you about the progress of your claim.")
        document.select("[data-print-page]").text() mustBe "Print or save this page"
        document.select(s"a[href='${routes.TaskListDashboardController.redirectToManageClaim().url}']").text() mustBe "return to your claims"
        verify(mockEuVatRefundsService).getSubmissionDateTime(mockitoEq(applicationId))(any[HeaderCarrier]())
      }
    }

    "redirects to journey recovery when the submission date and time cannot be retrieved" in {
      when(mockEuVatRefundsService.getSubmissionDateTime(mockitoEq(applicationId))(any[HeaderCarrier]()))
        .thenReturn(Future.failed(new RuntimeException("backend unavailable")))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, routes.SubmitClaimSuccessfulController.onPageLoad.url)).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "redirects to journey recovery when there is no application in session" in {
      val application = applicationBuilder().build()

      running(application) {
        val result = route(application, FakeRequest(GET, routes.SubmitClaimSuccessfulController.onPageLoad.url)).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe routes.JourneyRecoveryController.onPageLoad().url
      }
    }
  }
}
