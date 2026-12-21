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

package controllers.amend

import base.SpecBase
import config.FrontendAppConfig
import models.requests.AmendApplicationRequest
import models.responses.{AmendApplicationResponse, ApplicationDetailsResponse}
import models.{ApplicationDetails, UserAnswers}
import org.mockito.ArgumentMatchers.{any, eq as mockitoEq}
import org.mockito.Mockito.{never, verify, when}
import play.api.inject
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import queries.{ClaimApplicationResponseQuery, UpdateSequenceNumberQuery}
import repositories.SessionRepository
import uk.gov.hmrc.http.UpstreamErrorResponse
import views.html.amend.AmendSubmittedClaimView

import scala.concurrent.Future

class AmendSubmittedClaimControllerSpec extends SpecBase {

  private val applicationId = 777L

  private lazy val onPageLoadRoute =
    controllers.amend.routes.AmendSubmittedClaimController.onPageLoad(applicationId).url

  private lazy val onSubmitRoute =
    controllers.amend.routes.AmendSubmittedClaimController.onSubmit(applicationId).url

  "AmendSubmittedClaimController" - {

    "onPageLoad" - {

      "must return OK and the correct view" in {

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val request = FakeRequest(GET, onPageLoadRoute)
          val result = route(application, request).value
          val view = application.injector.instanceOf[AmendSubmittedClaimView]

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(applicationId)(request, messages(application)).toString
        }
      }

      "must return OK when there are no user answers" in {

        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, onPageLoadRoute)
          val result = route(application, request).value

          status(result) mustEqual OK
        }
      }
    }

    "onSubmit" - {

      val submittedClaim = ApplicationDetails(
        applicationId              = applicationId,
        applicationNumber          = Some("XI0000000001437940"),
        refundingCountryCode       = Some("EE"),
        applicationVersion         = None,
        periodStartDate            = None,
        periodEndDate              = None,
        applicantVatRegNumber      = None,
        applicantEmailAddress      = None,
        applicantTelephoneNumber   = None,
        representativeId           = None,
        representativeIdType       = None,
        representativeCountry      = None,
        representativeEmailAddress = None,
        representativeTelephoneNum = None,
        applicationLanguage        = None,
        bankAccountOwnerName       = None,
        bankAccountOwnerType       = None,
        ibanCode                   = None,
        bicCode                    = None,
        bankAccountCurrencyCode    = None,
        businessActivityCode1      = None,
        businessActivityCode2      = None,
        businessActivityCode3      = None,
        messageId                  = None,
        correlationId              = None,
        cipherText                 = None,
        encryptionStatus           = None,
        updateSeqNumber            = 4,
        applicationStatus          = Some("S"),
        submissionStatus           = Some("S")
      )

      val amendResponse = AmendApplicationResponse(newApplicationId = 778L, newUpdateSequenceNum = 1)

      "must create the amendment, save the new application id and sequence number, and redirect to the claim dashboard" in {
        when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
          .thenReturn(Future.successful(ApplicationDetailsResponse(List(submittedClaim))))
        when(mockEuVatRefundsService.amendApplication(any())(any()))
          .thenReturn(Future.successful(amendResponse))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(inject.bind[SessionRepository].toInstance(mockSessionRepository))
          .build()

        running(application) {
          val config = application.injector.instanceOf[FrontendAppConfig]
          val request = FakeRequest(POST, onSubmitRoute)
          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual config.claimDashboardUrl

          verify(mockEuVatRefundsService).amendApplication(mockitoEq(AmendApplicationRequest(applicationId, 4)))(any())
          verify(mockSessionRepository).set(
            org.mockito.ArgumentMatchers.argThat { (saved: UserAnswers) =>
              saved.get(ClaimApplicationResponseQuery).map(_.applicationId).contains(778L) &&
              saved.get(UpdateSequenceNumberQuery).contains(1)
            }
          )
        }
      }

      "must redirect to Journey Recovery when no application details are returned" in {
        when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
          .thenReturn(Future.successful(ApplicationDetailsResponse(Nil)))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val result = route(application, FakeRequest(POST, onSubmitRoute)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery when getting application details fails" in {
        when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
          .thenReturn(Future.failed(new RuntimeException("boom")))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val result = route(application, FakeRequest(POST, onSubmitRoute)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery and not save the session when the amendment fails" in {
        when(mockEuVatRefundsService.getApplicationDetails(any())(any()))
          .thenReturn(Future.successful(ApplicationDetailsResponse(List(submittedClaim))))
        when(mockEuVatRefundsService.amendApplication(any())(any()))
          .thenReturn(Future.failed(UpstreamErrorResponse("Lost update", 500)))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

        running(application) {
          val result = route(application, FakeRequest(POST, onSubmitRoute)).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
          verify(mockSessionRepository, never()).set(any())
        }
      }
    }
  }
}
