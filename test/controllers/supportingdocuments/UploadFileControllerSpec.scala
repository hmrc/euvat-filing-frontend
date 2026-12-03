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

package controllers.supportingdocuments

import base.SpecBase
import models.{FileStatus, UserAnswers}
import models.responses.{ApplicationResponse, CreateUploadTrackingResponse, UploadSummary, UploadSummaryResponse}
import org.jsoup.Jsoup
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as mockitoEq}
import org.mockito.Mockito.{never, verify, when}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import queries.{ClaimApplicationResponseQuery, UploadSummaryQuery}
import repositories.SessionRepository
import uk.gov.hmrc.http.UpstreamErrorResponse

import scala.concurrent.Future

class UploadFileControllerSpec extends SpecBase {

  private val applicationId = 133L
  private lazy val onPageLoadUrl = routes.UploadFileController.onPageLoad().url

  private val uploadTracking = CreateUploadTrackingResponse(
    reference = "ref-123",
    uploadUrl = "http://localhost:9570/upscan/upload-proxy",
    fields    = Map("key" -> "ref-123", "x-amz-algorithm" -> "AWS4-HMAC-SHA256")
  )

  private def summaryWithUpload(fileStatus: FileStatus) = UploadSummaryResponse(
    applicationId = applicationId,
    uploads = Seq(
      UploadSummary(
        uploadId   = "upload-1",
        reference  = "ref-existing",
        fileStatus = fileStatus,
        fileName   = Some("test.pdf"),
        uploadUrl  = Some("http://localhost:9570/upscan/existing-upload"),
        fields     = Some(Map("key" -> "ref-existing"))
      )
    )
  )

  private val userAnswersWithApplication =
    emptyUserAnswers
      .set(ClaimApplicationResponseQuery, ApplicationResponse(applicationId = applicationId, applicationNumber = "GB123456789", updateSeqNumber = 1))
      .success
      .value

  private def uploadTrackingReturns(result: Future[CreateUploadTrackingResponse]): Unit =
    when(mockEuVatRefundsService.createUploadTracking(any[Long]())(any())).thenReturn(result)

  private def uploadSummaryReturns(result: Future[Option[UploadSummaryResponse]]): Unit =
    when(mockEuVatRefundsService.getUploadSummary(any[Long]())(any())).thenReturn(result)

  private def sessionRepositoryThatSaves(): SessionRepository = {
    val sessionRepository = mock[SessionRepository]
    when(sessionRepository.set(any())).thenReturn(Future.successful(true))
    sessionRepository
  }

  private def applicationWith(summary: Option[UploadSummaryResponse], sessionRepository: SessionRepository = sessionRepositoryThatSaves()) = {
    uploadSummaryReturns(Future.successful(summary))
    uploadTrackingReturns(Future.successful(uploadTracking))
    applicationBuilder(userAnswers = Some(userAnswersWithApplication))
      .overrides(bind[SessionRepository].toInstance(sessionRepository))
      .build()
  }

//  private def applicationWithUpload = {
//    uploadSummaryReturns(Future.successful(Some(summaryWithUpload(FileStatus.Ready))))
//    uploadTrackingReturns(Future.successful(uploadTracking))
//    applicationBuilder(userAnswers = Some(userAnswersWithApplication)).build()
//  }

  private def applicationWithoutUploads = applicationWith(summary = None)
  private def applicationWithAwaitingUpload = applicationWith(summary = Some(summaryWithUpload(FileStatus.AwaitingUpload)))
  private def applicationWithReadyUpload = applicationWith(summary = Some(summaryWithUpload(FileStatus.Ready)))

  "UploadFileController.onPageLoad" - {

    "must start an upscan upload when the application has no uploads" in {
      val application = applicationWithoutUploads

      running(application) {
        val result = route(application, FakeRequest(GET, onPageLoadUrl)).value

        status(result) mustEqual OK
        verify(mockEuVatRefundsService).getUploadSummary(mockitoEq(applicationId))(any())
        verify(mockEuVatRefundsService).createUploadTracking(mockitoEq(applicationId))(any())
      }
    }

    "must reuse the upload awaiting a file and not start a new one" in {
      val application = applicationWithAwaitingUpload

      running(application) {
        val result = route(application, FakeRequest(GET, onPageLoadUrl)).value
        val content = contentAsString(result)

        status(result) mustEqual OK
        content must include("""action="http://localhost:9570/upscan/existing-upload"""")
        content must include("""name="key" value="ref-existing"""")
        verify(mockEuVatRefundsService, never()).createUploadTracking(any[Long]())(any())
      }
    }

    "must start a new upload when the existing upload is already uploaded (ready)" in {
      val application = applicationWithReadyUpload

      running(application) {
        val content = contentAsString(route(application, FakeRequest(GET, onPageLoadUrl)).value)

        content must include(s"""action="${uploadTracking.uploadUrl}"""")
        verify(mockEuVatRefundsService).createUploadTracking(mockitoEq(applicationId))(any())
      }
    }

    "must store the upload summary in the session" in {
      val sessionRepository = sessionRepositoryThatSaves()
      val summary = summaryWithUpload(FileStatus.AwaitingUpload)
      val application = applicationWith(summary = Some(summary), sessionRepository = sessionRepository)

      running(application) {
        status(route(application, FakeRequest(GET, onPageLoadUrl)).value) mustEqual OK

        val savedAnswers = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(sessionRepository).set(savedAnswers.capture())
        savedAnswers.getValue.get(UploadSummaryQuery).value mustEqual summary
      }
    }

    "must display the upload page as designed" in {
      val application = applicationWithoutUploads

      running(application) {
        val result = route(application, FakeRequest(GET, onPageLoadUrl)).value
        val content = contentAsString(result)

        status(result) mustEqual OK
        header("Cache-Control", result).value mustEqual "no-cache,no-store,max-age=0"
        onPageLoadUrl mustEqual "/file-eu-vat/supporting-documents/upload-file"
        content must include("<title>Upload file - EU VAT - GOV.UK</title>")
        content must include("<h1 class=\"govuk-label-wrapper\">")
        content must include(s"""<span class="govuk-caption-l">${messages(application)("supportingDocuments.caption")}</span>""")
        content must include(messages(application)("supportingDocuments.uploadFile.file.hint"))
        content must include("data-module=\"govuk-file-upload\"")
        content must include("""href="#" class="govuk-back-link" data-module="hmrc-back-link">Back</a>""")
        content must not include "fileuploadDescription"
      }
    }

    "must post the file straight to upscan with the upscan fields" in {
      val application = applicationWithReadyUpload

      running(application) {
        val content = contentAsString(route(application, FakeRequest(GET, onPageLoadUrl)).value)

        content must include(s"""action="${uploadTracking.uploadUrl}"""")
        content must include("""enctype="multipart/form-data"""")
        content must include("""name="key" value="ref-123"""")
        content must include("""name="x-amz-algorithm" value="AWS4-HMAC-SHA256"""")
        content must not include "csrfToken"
      }
    }

    "must make the file the last field in the upscan form, with the button inside the form" in {
      val application = applicationWithReadyUpload

      running(application) {
        val upscanForm = Jsoup.parse(contentAsString(route(application, FakeRequest(GET, onPageLoadUrl)).value)).getElementById("upscan-form")
        val fieldNames = upscanForm.select("input[name]").eachAttr("name")

        fieldNames.get(fieldNames.size - 1) mustBe "file"
        upscanForm.select("button[type=submit]").size mustBe 1
      }
    }

    "must show an error when upscan sends the user back with an error code" in {
      val application = applicationWithReadyUpload

      running(application) {
        val result = route(application, FakeRequest(GET, s"$onPageLoadUrl?key=ref-123&errorCode=EntityTooLarge")).value
        val content = contentAsString(result)

        status(result) mustEqual OK
        content must include(
          s"""<title>${messages(application)("error.title.prefix")} ${messages(application)("supportingDocuments.uploadFile.title")}"""
        )
        content must include(messages(application)("supportingDocuments.uploadFile.error.size"))
        content must include("""id="file-error"""")
        content must include("""aria-describedby="file-error file-hint"""")
        content must include("""href="#file"""")
      }
    }

    "must show the empty-file error when upscan reports the file is too small" in {
      val application = applicationWithReadyUpload

      running(application) {
        val content = contentAsString(route(application, FakeRequest(GET, s"$onPageLoadUrl?errorCode=EntityTooSmall")).value)

        content must include(messages(application)("supportingDocuments.uploadFile.error.empty"))
        content must not include messages(application)("supportingDocuments.uploadFile.error.required")
      }
    }

    "must redirect to Journey Recovery when the upload summary cannot be retrieved" in {
      uploadSummaryReturns(Future.failed(UpstreamErrorResponse("Service error", 500)))
      val application = applicationBuilder(userAnswers = Some(userAnswersWithApplication))
        .overrides(bind[SessionRepository].toInstance(sessionRepositoryThatSaves()))
        .build()

      running(application) {
        val result = route(application, FakeRequest(GET, onPageLoadUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        verify(mockEuVatRefundsService, never()).createUploadTracking(any[Long]())(any())
      }
    }

    "must redirect to Journey Recovery when the upload cannot be started" in {
      uploadSummaryReturns(Future.successful(None))
      uploadTrackingReturns(Future.failed(UpstreamErrorResponse("No application found", 404)))
      val application = applicationBuilder(userAnswers = Some(userAnswersWithApplication))
        .overrides(bind[SessionRepository].toInstance(sessionRepositoryThatSaves()))
        .build()

      running(application) {
        val result = route(application, FakeRequest(GET, onPageLoadUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery without starting an upload when there is no application id" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, onPageLoadUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        verify(mockEuVatRefundsService, never()).getUploadSummary(any[Long]())(any())
        verify(mockEuVatRefundsService, never()).createUploadTracking(any[Long]())(any())
      }
    }
  }
}
