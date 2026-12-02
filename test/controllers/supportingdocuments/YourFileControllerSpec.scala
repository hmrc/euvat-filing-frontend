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
import config.FrontendAppConfig
import connectors.EuVatRefundsConnector
import forms.supportingdocuments.YourFileFormProvider.{descriptionFieldName, descriptionMaxLength, descriptionMaxLengthMessage}
import models.responses.{AddAttachmentResponse, ApplicationResponse, UploadStatusResponse, UploadSummaryResponse}
import models.{FileStatus, UploadSummary, UserAnswers, YourFile}
import navigation.SupportingDocumentsNavigator
import org.jsoup.Jsoup
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as mockitoEq}
import org.mockito.Mockito.{never, reset, verify, verifyNoInteractions, when}
import org.scalatest.BeforeAndAfterEach
import pages.supportingdocuments.YourFilePage
import play.api.inject.bind
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import queries.ClaimApplicationResponseQuery
import repositories.SessionRepository
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.Future

class YourFileControllerSpec extends SpecBase with BeforeAndAfterEach {

  /*
   * Do not declare another mockEuVatRefundsService here.
   *
   * SpecBase already declares and binds mockEuVatRefundsService.
   * Declaring a local mock would mean the test stubs one instance while
   * the controller receives a different instance.
   */

  private val mockConnector =
    mock[EuVatRefundsConnector]

  private val mockNavigator =
    mock[SupportingDocumentsNavigator]

  private val applicationId =
    133L

  private val uploadId =
    "upload-123"

  private val reference =
    "reference-123"

  private val fileName =
    "receipt1.jpg"

  private val uploadUrl =
    "https://upscan.example/upload"

  private val applicationResponse =
    ApplicationResponse(
      applicationId     = applicationId,
      applicationNumber = "GB123456789",
      updateSeqNumber   = 1
    )

  private val readyFile =
    YourFile(
      uploadId    = uploadId,
      reference   = reference,
      filename    = Some(fileName),
      fileStatus  = FileStatus.Ready,
      description = Some("Supporting evidence")
    )

  private val awaitingFile =
    readyFile.copy(
      filename    = None,
      fileStatus  = FileStatus.AwaitingUpload,
      description = None
    )

  private val readySummary =
    UploadSummary(
      uploadId   = uploadId,
      reference  = reference,
      fileStatus = FileStatus.Ready,
      fileName   = Some(fileName),
      uploadUrl  = uploadUrl,
      fields     = Some(Map("key" -> reference))
    )

  private val awaitingSummary =
    readySummary.copy(
      fileStatus = FileStatus.AwaitingUpload,
      fileName   = None
    )

  private val baseAnswers =
    emptyUserAnswers
      .set(
        ClaimApplicationResponseQuery,
        applicationResponse
      )
      .success
      .value

  private val readyAnswers =
    baseAnswers
      .set(
        YourFilePage,
        readyFile
      )
      .success
      .value

  private val awaitingAnswers =
    baseAnswers
      .set(
        YourFilePage,
        awaitingFile
      )
      .success
      .value

  override protected def beforeEach(): Unit = {
    super.beforeEach()

    reset(
      mockConnector,
      mockEuVatRefundsService,
      mockNavigator,
      mockSessionRepository
    )

    when(
      mockSessionRepository.set(
        any[UserAnswers]
      )
    ).thenReturn(
      Future.successful(true)
    )

    when(
      mockNavigator.navigateFromYourFilePage()
    ).thenReturn(
      routes.UploadedFilesController.onPageLoad()
    )
  }

  private def application(
    answers: UserAnswers = readyAnswers
  ) =
    applicationBuilder(
      userAnswers = Some(answers)
    )
      .overrides(
        bind[SessionRepository]
          .toInstance(mockSessionRepository),
        bind[EuVatRefundsConnector]
          .toInstance(mockConnector),
        bind[SupportingDocumentsNavigator]
          .toInstance(mockNavigator)
      )
      .build()

  private def stubUploadSummary(
    upload: UploadSummary
  ): Unit =
    when(
      mockConnector.getUploadSummary(
        mockitoEq(applicationId)
      )(
        any[HeaderCarrier]
      )
    ).thenReturn(
      Future.successful(
        UploadSummaryResponse(
          applicationId = applicationId,
          uploads       = Seq(upload)
        )
      )
    )

  "YourFileController.onPageLoad" - {

    "render a Ready upload and save the resolved upload details" in {
      stubUploadSummary(readySummary)

      val app =
        application(baseAnswers)

      running(app) {
        val request =
          FakeRequest(
            GET,
            s"${routes.YourFileController.onPageLoad().url}?key=$reference"
          )

        val result =
          route(app, request).value

        status(result) mustBe OK

        val document =
          Jsoup.parse(
            contentAsString(result)
          )

        document
          .select("strong.govuk-tag.govuk-tag--green")
          .text() mustBe
          messages(app)(
            "supportingDocuments.uploadFile.status.uploadedTag"
          )

        contentAsString(result) must include(fileName)

        document
          .select("#fileupload-description")
          .size() mustBe 1

        document
          .select(
            s"form[action='${routes.YourFileController.onSubmit().url}'] button"
          )
          .attr("type") mustBe "submit"

        val answersCaptor =
          ArgumentCaptor.forClass(
            classOf[UserAnswers]
          )

        verify(mockSessionRepository)
          .set(answersCaptor.capture())

        answersCaptor.getValue
          .get(YourFilePage) mustBe
          Some(
            YourFile(
              uploadId    = uploadId,
              reference   = reference,
              filename    = Some(fileName),
              fileStatus  = FileStatus.Ready,
              description = None
            )
          )
      }
    }

    "render an AwaitingUpload state with polling configuration" in {
      stubUploadSummary(awaitingSummary)

      val app =
        application(baseAnswers)

      running(app) {
        val request =
          FakeRequest(
            GET,
            s"${routes.YourFileController.onPageLoad().url}?key=$reference"
          )

        val result =
          route(app, request).value

        status(result) mustBe OK

        val document =
          Jsoup.parse(
            contentAsString(result)
          )

        val pollingConfig =
          document.select("#uploadStatusConfig")

        pollingConfig.size() mustBe 1

        pollingConfig
          .attr("data-status-url") mustBe
          routes.YourFileController
            .uploadStatus(uploadId)
            .url

        /*
         * Use the real test configuration rather than mocking the whole
         * FrontendAppConfig used by the Twirl layouts.
         */
        val appConfig =
          app.injector.instanceOf[FrontendAppConfig]

        pollingConfig
          .attr("data-refresh-interval-ms") mustBe
          (
            appConfig.uploadStatusRefreshIntervalSeconds *
              1000
          ).toString

        pollingConfig
          .attr("data-max-poll-ms") mustBe
          (
            appConfig.uploadStatusMaxPollSeconds *
              1000
          ).toString

        pollingConfig
          .attr("data-is-final") mustBe
          "false"
      }
    }

    "reuse the stored reference when the key query parameter is absent" in {
      stubUploadSummary(readySummary)

      val app =
        application(readyAnswers)

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .onPageLoad()
                .url
            )
          ).value

        status(result) mustBe OK

        verify(mockConnector)
          .getUploadSummary(
            mockitoEq(applicationId)
          )(
            any[HeaderCarrier]
          )
      }
    }

    "redirect to the upload page when the application ID is unavailable" in {
      val answers =
        emptyUserAnswers
          .set(
            YourFilePage,
            readyFile
          )
          .success
          .value

      val app =
        application(answers)

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .onPageLoad()
                .url
            )
          ).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.UploadFileController
            .onPageLoad()
            .url

        verifyNoInteractions(mockConnector)
      }
    }

    "redirect to the upload page when no reference is available" in {
      val app =
        application(baseAnswers)

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .onPageLoad()
                .url
            )
          ).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.UploadFileController
            .onPageLoad()
            .url

        verifyNoInteractions(mockConnector)
      }
    }

    "redirect to the upload page when no matching upload is found" in {
      when(
        mockConnector.getUploadSummary(
          mockitoEq(applicationId)
        )(
          any[HeaderCarrier]
        )
      ).thenReturn(
        Future.successful(
          UploadSummaryResponse(
            applicationId = applicationId,
            uploads       = Seq.empty
          )
        )
      )

      val app =
        application(baseAnswers)

      running(app) {
        val request =
          FakeRequest(
            GET,
            s"${routes.YourFileController.onPageLoad().url}?key=$reference"
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.UploadFileController
            .onPageLoad()
            .url
      }
    }

    "clear YourFilePage and redirect to the upload page with an UploadFailed error when the upload has Failed" in {
      stubUploadSummary(
        readySummary.copy(
          fileStatus = FileStatus.Failed,
          fileName   = None
        )
      )

      val app =
        application(readyAnswers)

      running(app) {
        val request =
          FakeRequest(
            GET,
            s"${routes.YourFileController.onPageLoad().url}?key=$reference"
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          (
            routes.UploadFileController
              .onPageLoad()
              .url +
              "?errorCode=UploadFailed"
          )

        val answersCaptor =
          ArgumentCaptor.forClass(
            classOf[UserAnswers]
          )

        verify(mockSessionRepository)
          .set(answersCaptor.capture())

        answersCaptor.getValue
          .get(YourFilePage) mustBe None
      }
    }
  }

  "YourFileController.uploadStatus" - {

    "return isFinal false while the upload is awaiting completion" in {
      when(
        mockConnector.getUploadStatus(
          mockitoEq(uploadId)
        )(
          any[HeaderCarrier]
        )
      ).thenReturn(
        Future.successful(
          UploadStatusResponse(
            fileStatus = FileStatus.AwaitingUpload
          )
        )
      )

      val app =
        application()

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .uploadStatus(uploadId)
                .url
            )
          ).value

        status(result) mustBe OK

        contentAsJson(result) mustBe
          Json.obj(
            "fileStatus" -> "AWAITING_UPLOAD",
            "isFinal"    -> false
          )
      }
    }

    "return isFinal true and the filename when the upload is Ready" in {
      when(
        mockConnector.getUploadStatus(
          mockitoEq(uploadId)
        )(
          any[HeaderCarrier]
        )
      ).thenReturn(
        Future.successful(
          UploadStatusResponse(
            fileStatus   = FileStatus.Ready,
            fileName     = Some(fileName),
            fileMimeType = Some("image/jpeg"),
            fileSize     = Some(1024L)
          )
        )
      )

      val app =
        application()

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .uploadStatus(uploadId)
                .url
            )
          ).value

        status(result) mustBe OK

        contentAsJson(result) mustBe
          Json.obj(
            "fileStatus" -> "READY",
            "fileName"   -> fileName,
            "isFinal"    -> true
          )
      }
    }

    "return the upload error redirect when the upload has Failed" in {
      when(
        mockConnector.getUploadStatus(
          mockitoEq(uploadId)
        )(
          any[HeaderCarrier]
        )
      ).thenReturn(
        Future.successful(
          UploadStatusResponse(
            fileStatus = FileStatus.Failed
          )
        )
      )

      val app =
        application()

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .uploadStatus(uploadId)
                .url
            )
          ).value

        status(result) mustBe OK

        contentAsJson(result) mustBe
          Json.obj(
            "isFinal" -> true,
            "redirectUrl" ->
              (
                routes.UploadFileController
                  .onPageLoad()
                  .url +
                  "?errorCode=UploadFailed"
              )
          )
      }
    }

    "propagate a connector failure" in {
      val exception =
        new RuntimeException(
          "Status lookup failed"
        )

      when(
        mockConnector.getUploadStatus(
          mockitoEq(uploadId)
        )(
          any[HeaderCarrier]
        )
      ).thenReturn(
        Future.failed(exception)
      )

      val app =
        application()

      running(app) {
        val result =
          route(
            app,
            FakeRequest(
              GET,
              routes.YourFileController
                .uploadStatus(uploadId)
                .url
            )
          ).value

        result.failed.futureValue mustBe exception
      }
    }
  }

  "YourFileController.onSubmit" - {

    "add the attachment, update the sequence number, clear YourFilePage and navigate" in {
      val newSequenceNumber =
        2

      when(
        mockEuVatRefundsService
          .addUploadedAttachment(
            mockitoEq(applicationId),
            mockitoEq(uploadId),
            mockitoEq(
              Some("A receipt for travel")
            ),
            mockitoEq(
              applicationResponse.updateSeqNumber
            )
          )(
            any[HeaderCarrier]
          )
      ).thenReturn(
        Future.successful(
          AddAttachmentResponse(
            attachmentNumber     = 4,
            updateSequenceNumber = newSequenceNumber
          )
        )
      )

      val app =
        application()

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName ->
              "A receipt for travel"
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.UploadedFilesController
            .onPageLoad()
            .url

        verify(mockEuVatRefundsService)
          .addUploadedAttachment(
            mockitoEq(applicationId),
            mockitoEq(uploadId),
            mockitoEq(
              Some("A receipt for travel")
            ),
            mockitoEq(
              applicationResponse.updateSeqNumber
            )
          )(
            any[HeaderCarrier]
          )

        val answersCaptor =
          ArgumentCaptor.forClass(
            classOf[UserAnswers]
          )

        verify(mockSessionRepository)
          .set(answersCaptor.capture())

        val savedAnswers =
          answersCaptor.getValue

        savedAnswers
          .get(ClaimApplicationResponseQuery)
          .value
          .updateSeqNumber mustBe
          newSequenceNumber

        savedAnswers
          .get(YourFilePage) mustBe None

        verify(mockNavigator)
          .navigateFromYourFilePage()
      }
    }

    "pass None when the optional description is empty" in {
      when(
        mockEuVatRefundsService
          .addUploadedAttachment(
            mockitoEq(applicationId),
            mockitoEq(uploadId),
            mockitoEq(None),
            mockitoEq(
              applicationResponse.updateSeqNumber
            )
          )(
            any[HeaderCarrier]
          )
      ).thenReturn(
        Future.successful(
          AddAttachmentResponse(
            attachmentNumber     = 4,
            updateSequenceNumber = 2
          )
        )
      )

      val app =
        application()

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName -> ""
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        verify(mockEuVatRefundsService)
          .addUploadedAttachment(
            mockitoEq(applicationId),
            mockitoEq(uploadId),
            mockitoEq(None),
            mockitoEq(
              applicationResponse.updateSeqNumber
            )
          )(
            any[HeaderCarrier]
          )
      }
    }

    "show the description validation error without adding the attachment" in {
      val invalidDescription =
        "x" * (descriptionMaxLength + 1)

      val app =
        application()

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName ->
              invalidDescription
          )

        val result =
          route(app, request).value

        status(result) mustBe BAD_REQUEST

        contentAsString(result) must include(
          messages(app)(
            descriptionMaxLengthMessage,
            descriptionMaxLength
          )
        )

        val document =
          Jsoup.parse(
            contentAsString(result)
          )

        document
          .select(".govuk-error-summary__list a")
          .attr("href") mustBe
          "#fileupload-description"

        document
          .select("#fileupload-description")
          .text() mustBe
          invalidDescription

        verify(
          mockEuVatRefundsService,
          never()
        ).addUploadedAttachment(
          any[Long],
          any[String],
          any[Option[String]],
          any[Int]
        )(
          any[HeaderCarrier]
        )
      }
    }

    "redirect to the upload page when YourFilePage is missing" in {
      val app =
        application(baseAnswers)

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName ->
              "Supporting evidence"
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.UploadFileController
            .onPageLoad()
            .url

        verifyNoInteractions(
          mockEuVatRefundsService
        )
      }
    }

    "redirect to journey recovery when application details are missing" in {
      val answers =
        emptyUserAnswers
          .set(
            YourFilePage,
            readyFile
          )
          .success
          .value

      val app =
        application(answers)

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName ->
              "Supporting evidence"
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.routes.JourneyRecoveryController
            .onPageLoad()
            .url

        verifyNoInteractions(
          mockEuVatRefundsService
        )
      }
    }

    "redirect to YourFilePage without adding attachment when upload is not Ready" in {
      val app =
        application(awaitingAnswers)

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName ->
              "Supporting evidence"
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.YourFileController
            .onPageLoad()
            .url

        verifyNoInteractions(
          mockEuVatRefundsService
        )
      }
    }

    "propagate an attachment failure without updating the session" in {
      val exception =
        new RuntimeException(
          "Cande failure"
        )

      when(
        mockEuVatRefundsService
          .addUploadedAttachment(
            mockitoEq(applicationId),
            mockitoEq(uploadId),
            mockitoEq(
              Some("Supporting evidence")
            ),
            mockitoEq(
              applicationResponse.updateSeqNumber
            )
          )(
            any[HeaderCarrier]
          )
      ).thenReturn(
        Future.failed(exception)
      )

      val app =
        application()

      running(app) {
        val request =
          FakeRequest(
            POST,
            routes.YourFileController
              .onSubmit()
              .url
          ).withFormUrlEncodedBody(
            descriptionFieldName ->
              "Supporting evidence"
          )

        val result =
          route(app, request).value

        result.failed.futureValue mustBe exception

        verify(
          mockSessionRepository,
          never()
        ).set(
          any[UserAnswers]
        )
      }
    }
  }

  "YourFileController.onRemove" - {

    "remove YourFilePage and return to the upload form" in {
      val app =
        application()

      running(app) {
        val request =
          FakeRequest(
            GET,
            routes.YourFileController
              .onRemove()
              .url
          )

        val result =
          route(app, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.UploadFileController
            .onPageLoad()
            .url

        val answersCaptor =
          ArgumentCaptor.forClass(
            classOf[UserAnswers]
          )

        verify(mockSessionRepository)
          .set(answersCaptor.capture())

        answersCaptor.getValue
          .get(YourFilePage) mustBe None
      }
    }
  }

  "YourFileController.onRemove" - {

    lazy val removeUrl = routes.YourFileController.onRemove().url

    "must delete the upload, clear the file from the session and redirect to the upload page" in {
      when(mockEuVatRefundsService.deleteUpload(any[Long](), any())(any())).thenReturn(Future.unit)
      val application = applicationWithMockSessionRepository(answersWithApplicationAndUpload)

      running(application) {
        val result = route(application, FakeRequest(GET, removeUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.UploadFileController.onPageLoad().url
        verify(mockEuVatRefundsService).deleteUpload(mockitoEq(applicationId), mockitoEq(reference))(any())

        val savedAnswers = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(savedAnswers.capture())
        savedAnswers.getValue.get(YourFilePage) mustBe None
        savedAnswers.getValue.get(UploadedFileStatusQuery) mustBe None
      }
    }

    "must redirect to Journey Recovery and keep the file when the delete fails" in {
      when(mockEuVatRefundsService.deleteUpload(any[Long](), any())(any()))
        .thenReturn(Future.failed(UpstreamErrorResponse("Service error", 500)))
      val application = applicationWithMockSessionRepository(answersWithApplicationAndUpload)

      running(application) {
        val result = route(application, FakeRequest(GET, removeUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        verify(mockSessionRepository, never()).set(any())
      }
    }

    "must not call the backend when there is no file in the session" in {
      val application = applicationWithMockSessionRepository(answersWithApplication)

      running(application) {
        val result = route(application, FakeRequest(GET, removeUrl)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.UploadFileController.onPageLoad().url
        verify(mockEuVatRefundsService, never()).deleteUpload(any[Long](), any())(any())
      }
    }
  }
}
