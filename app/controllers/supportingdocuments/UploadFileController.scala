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

import config.FrontendAppConfig
import controllers.actions.*
import forms.supportingdocuments.UploadFileFormProvider
import forms.supportingdocuments.UploadFileFormProvider.fileErrorKey
import models.requests.GetAllAttachmentsRequest
import models.responses.{UploadFileError, UploadSummaryResponse}
import models.{Attachment, FileStatus, UserAnswers}
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.*
import queries.{ClaimApplicationResponseQuery, UploadSummaryQuery}
import repositories.SessionRepository
import services.EuVatRefundsService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import uk.gov.hmrc.play.http.HeaderCarrierConverter
import views.html.supportingdocuments.UploadFileView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class UploadFileController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  formProvider: UploadFileFormProvider,
  euVatRefundsService: EuVatRefundsService,
  sessionRepository: SessionRepository,
  appConfig: FrontendAppConfig,
  val controllerComponents: MessagesControllerComponents,
  view: UploadFileView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  private def form: Form[Option[String]] = formProvider()

  def onPageLoad(): Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)

    request.userAnswers.get(ClaimApplicationResponseQuery).map(_.applicationId) match {
      case None =>
        logger.warn("Missing applicationId when starting a supporting document upload")
        Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))

      case Some(applicationId) =>
        val preparedForm = request
          .getQueryString("errorCode")
          .map(UploadFileError.fromUpscanErrorCode)
          .fold(form)(error => form.withError(fileErrorKey, error.messageKey))

        (for {
          attachments <- euVatRefundsService.getAllAttachments(
                           GetAllAttachmentsRequest(applicationId = applicationId, maxNumber = Some(appConfig.supportingDocumentsMaxFiles))
                         )
          remaining = remainingSpace(attachments.attachments)
          result <-
            if (attachments.totalAttachments >= appConfig.supportingDocumentsMaxFiles) {
              logger.info(s"Application $applicationId already has the maximum number of files, returning to the uploaded files page")
              Future.successful(Redirect(routes.UploadedFilesController.onPageLoad()))
            } else {
              prepareUpload(applicationId, remaining, request.userAnswers).map { case (uploadUrl, fields) =>
                Ok(view(preparedForm, uploadUrl, fields)).withHeaders("Cache-Control" -> "no-store")
              }
            }
        } yield result)
          .recover { case ex =>
            logger.error(s"Could not start a supporting document upload for application $applicationId", ex)
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
          }
    }
  }

  private def remainingSpace(attachments: Seq[Attachment]): Long =
    (appConfig.supportingDocumentsMaxTotalFileSize - attachments.flatMap(_.fileSize).map(_.toLong * 1024).sum).max(1L)

  private def prepareUpload(applicationId: Long, remaining: Long, userAnswers: UserAnswers)(implicit
    hc: HeaderCarrier
  ): Future[(String, Map[String, String])] =
    for {
      summary <- euVatRefundsService.getUploadSummary(applicationId)
      _       <- storeSummary(userAnswers, summary)
      upload  <- reusableUpload(summary, remaining).fold(startNewUpload(applicationId, remaining))(Future.successful)
    } yield upload

  private def reusableUpload(summary: Option[UploadSummaryResponse], remaining: Long): Option[(String, Map[String, String])] =
    if (remaining == appConfig.supportingDocumentsMaxTotalFileSize) awaitingUpload(summary) else None

  private def awaitingUpload(summary: Option[UploadSummaryResponse]): Option[(String, Map[String, String])] =
    for {
      upload <- summary.flatMap(_.uploads.find(_.fileStatus == FileStatus.AwaitingUpload))
      fields <- upload.fields
    } yield {
      logger.info(s"Reusing upload ${upload.reference} that is awaiting upload")
      (upload.uploadUrl, fields)
    }

  private def startNewUpload(applicationId: Long, maximumFileSize: Long)(implicit hc: HeaderCarrier): Future[(String, Map[String, String])] =
    euVatRefundsService
      .createUploadTracking(applicationId, maximumFileSize)
      .map(uploadTracking => (uploadTracking.uploadUrl, uploadTracking.fields))

  private def storeSummary(userAnswers: UserAnswers, summary: Option[UploadSummaryResponse]): Future[Unit] = {
    val updatedAnswers = summary match {
      case Some(value) => userAnswers.set(UploadSummaryQuery, value)
      case None        => userAnswers.remove(UploadSummaryQuery)
    }
    Future.fromTry(updatedAnswers).flatMap(sessionRepository.set).map(_ => ())
  }

}
