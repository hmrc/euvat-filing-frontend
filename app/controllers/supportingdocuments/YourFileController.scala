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
import connectors.EuVatRefundsConnector
import controllers.actions.*
import forms.supportingdocuments.YourFileFormProvider
import models.responses.ApplicationResponse
import models.{FailureDetails, FailureReason, FileStatus, UploadSummary, UserAnswers, YourFile}
import navigation.SupportingDocumentsNavigator
import pages.supportingdocuments.YourFilePage
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.libs.json.Json
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, RequestHeader, Result}
import queries.ClaimApplicationResponseQuery
import repositories.SessionRepository
import services.EuVatRefundsService
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import uk.gov.hmrc.play.http.HeaderCarrierConverter
import views.html.supportingdocuments.YourFileView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class YourFileController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  navigator: SupportingDocumentsNavigator,
  sessionRepository: SessionRepository,
  euVatRefundsConnector: EuVatRefundsConnector,
  euVatRefundsService: EuVatRefundsService,
  appConfig: FrontendAppConfig,
  formProvider: YourFileFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: YourFileView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(): Action[AnyContent] =
    (identify andThen getData andThen requireData).async { implicit request =>

      val applicationId =
        request.userAnswers
          .get(ClaimApplicationResponseQuery)
          .map(_.applicationId)

      val reference =
        request
          .getQueryString("key")
          .orElse(
            request.userAnswers
              .get(YourFilePage)
              .map(_.reference)
          )

      (applicationId, reference) match {
        case (Some(id), Some(uploadReference)) =>
          loadUpload(
            applicationId = id,
            reference     = uploadReference,
            userAnswers   = request.userAnswers
          )

        case (None, _) =>
          logger.warn(
            "Application ID was not available when loading the Your File page"
          )

          Future.successful(
            Redirect(
              routes.UploadFileController.onPageLoad()
            )
          )

        case (_, None) =>
          logger.warn(
            "Upscan reference was not available when loading the Your File page"
          )

          Future.successful(
            Redirect(
              routes.UploadFileController.onPageLoad()
            )
          )
      }
    }

  def uploadStatus(
    uploadId: String
  ): Action[AnyContent] =
    (identify andThen getData andThen requireData).async { implicit request =>

      euVatRefundsConnector
        .getUploadStatus(uploadId)
        .map { response =>
          response.fileStatus match {
            case FileStatus.AwaitingUpload =>
              Ok(
                Json.obj(
                  "fileStatus" -> response.fileStatus,
                  "isFinal"    -> false
                )
              )

            case FileStatus.Ready =>
              Ok(
                Json.obj(
                  "fileStatus" -> response.fileStatus,
                  "fileName"   -> response.fileName,
                  "isFinal"    -> true
                )
              )

            case FileStatus.Failed =>
              Ok(
                Json.obj(
                  "isFinal" -> true,
                  "redirectUrl" ->
                    uploadFailedUrl(
                      response.failureDetails
                    )
                )
              )
          }
        }
    }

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
  import connectors.EuVatRefundsConnector
  import controllers.actions.*
  import forms.supportingdocuments.YourFileFormProvider
  import models.responses.ApplicationResponse
  import models.{FailureDetails, FailureReason, FileStatus, UploadSummary, UserAnswers, YourFile}
  import navigation.SupportingDocumentsNavigator
  import pages.supportingdocuments.YourFilePage
  import play.api.Logging
  import play.api.i18n.{I18nSupport, MessagesApi}
  import play.api.libs.json.Json
  import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, RequestHeader, Result}
  import queries.ClaimApplicationResponseQuery
  import repositories.SessionRepository
  import services.EuVatRefundsService
  import uk.gov.hmrc.http.HeaderCarrier
  import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
  import uk.gov.hmrc.play.http.HeaderCarrierConverter
  import views.html.supportingdocuments.YourFileView

  import javax.inject.Inject
  import scala.concurrent.{ExecutionContext, Future}

  class YourFileController @Inject() (
                                       override val messagesApi: MessagesApi,
                                       identify: IdentifierAction,
                                       getData: DataRetrievalAction,
                                       requireData: DataRequiredAction,
                                       navigator: SupportingDocumentsNavigator,
                                       sessionRepository: SessionRepository,
                                       euVatRefundsConnector: EuVatRefundsConnector,
                                       euVatRefundsService: EuVatRefundsService,
                                       appConfig: FrontendAppConfig,
                                       formProvider: YourFileFormProvider,
                                       val controllerComponents: MessagesControllerComponents,
                                       view: YourFileView
                                     )(implicit ec: ExecutionContext)
    extends FrontendBaseController
      with I18nSupport
      with Logging {

    def onPageLoad(): Action[AnyContent] =
      (identify andThen getData andThen requireData).async { implicit request =>

        val applicationId =
          request.userAnswers
            .get(ClaimApplicationResponseQuery)
            .map(_.applicationId)

        val reference =
          request
            .getQueryString("key")
            .orElse(
              request.userAnswers
                .get(YourFilePage)
                .map(_.reference)
            )

        (applicationId, reference) match {
          case (Some(id), Some(uploadReference)) =>
            loadUpload(
              applicationId = id,
              reference     = uploadReference,
              userAnswers   = request.userAnswers
            )

          case (None, _) =>
            logger.warn(
              "Application ID was not available when loading the Your File page"
            )

            Future.successful(
              Redirect(
                routes.UploadFileController.onPageLoad()
              )
            )

          case (_, None) =>
            logger.warn(
              "Upscan reference was not available when loading the Your File page"
            )

            Future.successful(
              Redirect(
                routes.UploadFileController.onPageLoad()
              )
            )
        }
      }

    def uploadStatus(
                      uploadId: String
                    ): Action[AnyContent] =
      (identify andThen getData andThen requireData).async { implicit request =>

        euVatRefundsConnector
          .getUploadStatus(uploadId)
          .map { response =>
            response.fileStatus match {
              case FileStatus.AwaitingUpload =>
                Ok(
                  Json.obj(
                    "fileStatus" -> response.fileStatus,
                    "isFinal"    -> false
                  )
                )

              case FileStatus.Ready =>
                Ok(
                  Json.obj(
                    "fileStatus" -> response.fileStatus,
                    "fileName"   -> response.fileName,
                    "isFinal"    -> true
                  )
                )

              case FileStatus.Failed =>
                Ok(
                  Json.obj(
                    "isFinal" -> true,
                    "redirectUrl" ->
                      uploadFailedUrl(
                        response.failureDetails
                      )
                  )
                )
            }
          }
      }

      def onRemove(): Action[AnyContent] =
        (identify andThen getData andThen requireData).async { implicit request =>

          val applicationId =
            request.userAnswers
              .get(ClaimApplicationResponseQuery)
              .map(_.applicationId)

          val reference =
            request.userAnswers
              .get(YourFilePage)
              .map(_.reference)

          (applicationId, reference) match {
            case (Some(id), Some(uploadReference)) =>
              euVatRefundsService
                .deleteUpload(id, uploadReference)
                .flatMap(_ => clearUpload(request.userAnswers))
                .map { _ =>
                  Redirect(
                    routes.UploadFileController.onPageLoad()
                  )
                }
                .recover { case ex =>
                  logger.error(
                    s"Could not delete upload $uploadReference for application $id",
                    ex
                  )

                  Redirect(
                    controllers.routes.JourneyRecoveryController.onPageLoad()
                  )
                }

            case _ =>
              logger.warn(
                s"Nothing to delete when removing upload: applicationId=$applicationId, reference=$reference"
              )

              clearUpload(request.userAnswers).map { _ =>
                Redirect(
                  routes.UploadFileController.onPageLoad()
                )
              }
          }
        }

        clearUpload(request.userAnswers).map { _ =>
          Redirect(
            routes.UploadFileController.onPageLoad()
          )
        }
  }

  def onSubmit(): Action[AnyContent] =
    (identify andThen getData andThen requireData).async { implicit request =>

      implicit val hc: HeaderCarrier =
        HeaderCarrierConverter.fromRequestAndSession(
          request,
          request.session
        )

      (
        request.userAnswers.get(YourFilePage),
        request.userAnswers.get(ClaimApplicationResponseQuery)
      ) match {
        case (None, _) =>
          Future.successful(
            Redirect(
              routes.UploadFileController.onPageLoad()
            )
          )

        case (_, None) =>
          logger.warn(
            "Missing application details when adding a supporting document"
          )

          Future.successful(
            Redirect(
              controllers.routes.JourneyRecoveryController.onPageLoad()
            )
          )

        case (Some(yourFile), Some(_)) if yourFile.fileStatus != FileStatus.Ready =>
          logger.warn(
            s"Attempt to add attachment before upload ${yourFile.uploadId} was ready"
          )

          Future.successful(
            Redirect(
              routes.YourFileController.onPageLoad()
            )
          )

        case (Some(yourFile), Some(application)) =>
          formProvider()
            .bindFromRequest()
            .fold(
              formWithErrors =>
                Future.successful(
                  BadRequest(
                    renderView(
                      yourFile = yourFile,
                      form     = formWithErrors
                    )
                  )
                ),
              description =>
                euVatRefundsService
                  .addUploadedAttachment(
                    applicationId        = application.applicationId,
                    uploadId             = yourFile.uploadId,
                    fileDescription      = description,
                    updateSequenceNumber = application.updateSeqNumber
                  )
                  .flatMap { response =>
                    saveAttachmentResultAndNavigate(
                      updatedSequenceNumber = response.updateSequenceNumber,
                      application           = application,
                      userAnswers           = request.userAnswers
                    )
                  }
            )
      }
    }

  private def saveAttachmentResultAndNavigate(
                                               updatedSequenceNumber: Int,
                                               application: ApplicationResponse,
                                               userAnswers: UserAnswers
                                             ): Future[Result] = {

    val updatedApplication =
      application.copy(
        updateSeqNumber = updatedSequenceNumber
      )

    for {
      answersWithUpdatedApplication <-
        Future.fromTry(
          userAnswers.set(
            ClaimApplicationResponseQuery,
            updatedApplication
          )
        )

      updatedAnswers <-
        Future.fromTry(
          answersWithUpdatedApplication.remove(
            YourFilePage
          )
        )

      _ <-
        sessionRepository.set(updatedAnswers)

    } yield Redirect(
      navigator.navigateFromYourFilePage()
    )
  }

  private def loadUpload(
                          applicationId: Long,
                          reference: String,
                          userAnswers: UserAnswers
                        )(implicit request: RequestHeader): Future[Result] =
    euVatRefundsConnector
      .getUploadSummary(applicationId)
      .flatMap { response =>
        response.uploads
          .find(_.reference == reference) match {
          case None =>
            logger.warn(
              s"No upload was found for application $applicationId and reference $reference"
            )

            Future.successful(
              Redirect(
                routes.UploadFileController.onPageLoad()
              )
            )

          case Some(upload) =>
            handleUpload(
              applicationId = applicationId,
              upload        = upload,
              userAnswers   = userAnswers
            )
        }
      }

  private def handleUpload(
                            applicationId: Long,
                            upload: UploadSummary,
                            userAnswers: UserAnswers
                          )(implicit request: RequestHeader): Future[Result] =
    upload.fileStatus match {
      case FileStatus.Failed =>
        logger.warn(
          s"Upload ${upload.uploadId} failed for application $applicationId"
        )

        clearUpload(userAnswers).map { _ =>
          Redirect(
            routes.UploadFileController
              .onPageLoad()
              .url +
              "?errorCode=UploadFailed"
          )
        }

      case FileStatus.AwaitingUpload | FileStatus.Ready =>
        val existingDescription =
          userAnswers
            .get(YourFilePage)
            .filter(_.uploadId == upload.uploadId)
            .flatMap(_.description)

        val yourFile =
          YourFile(
            uploadId    = upload.uploadId,
            reference   = upload.reference,
            filename    = upload.fileName,
            fileStatus  = upload.fileStatus,
            description = existingDescription
          )

        saveAndRender(
          yourFile    = yourFile,
          userAnswers = userAnswers
        )
    }

  private def saveAndRender(
                             yourFile: YourFile,
                             userAnswers: UserAnswers
                           )(implicit request: RequestHeader): Future[Result] =
    for {
      updatedAnswers <-
        Future.fromTry(
          userAnswers.set(
            YourFilePage,
            yourFile
          )
        )

      _ <-
        sessionRepository.set(updatedAnswers)

    } yield {
      Ok(
        renderView(
          yourFile = yourFile,
          form     = formProvider().fill(yourFile.description)
        )
      )
    }

  private def renderView(
                          yourFile: YourFile,
                          form: play.api.data.Form[Option[String]]
                        )(implicit request: RequestHeader) =
    view(
      yourFile = yourFile,
      form     = form,
      statusUrl = routes.YourFileController
        .uploadStatus(yourFile.uploadId)
        .url,
      refreshIntervalSeconds = appConfig.uploadStatusRefreshIntervalSeconds,
      maxPollSeconds         = appConfig.uploadStatusMaxPollSeconds,
      timeoutUrl             = routes.UploadFileController.onPageLoad()
    )

  private def clearUpload(
                           userAnswers: UserAnswers
                         ): Future[Unit] =
    Future
      .fromTry(
        userAnswers.remove(YourFilePage)
      )
      .flatMap(sessionRepository.set)
      .map(_ => ())

  private def uploadFailureErrorCode(
                                      failureDetails: Option[FailureDetails]
                                    ): String =
    failureDetails match {
      case Some(
      FailureDetails(
      FailureReason.Quarantine,
      _
      )
      ) =>
        "Quarantined"

      case Some(
      FailureDetails(
      FailureReason.Rejected,
      _
      )
      ) =>
        "UploadFailed"

      case Some(
      FailureDetails(
      FailureReason.Unknown,
      _
      )
      ) =>
        "UploadFailed"

      case None =>
        "UploadFailed"
    }

  private def uploadFailedUrl(
                               failureDetails: Option[FailureDetails]
                             ): String = {

    val errorCode =
      uploadFailureErrorCode(failureDetails)

    routes.UploadFileController
      .onPageLoad()
      .url +
      s"?errorCode=$errorCode"
  }

}
def onRemove(): Action[AnyContent] =
  (identify andThen getData andThen requireData).async { implicit request =>

    val applicationId =
      request.userAnswers
        .get(ClaimApplicationResponseQuery)
        .map(_.applicationId)

    val reference =
      request.userAnswers
        .get(YourFilePage)
        .map(_.reference)

    (applicationId, reference) match {
      case (Some(id), Some(uploadReference)) =>
        euVatRefundsService
          .deleteUpload(id, uploadReference)
          .flatMap(_ => clearUpload(request.userAnswers))
          .map { _ =>
            Redirect(
              routes.UploadFileController.onPageLoad()
            )
          }
          .recover { case ex =>
            logger.error(
              s"Could not delete upload $uploadReference for application $id",
              ex
            )

            Redirect(
              controllers.routes.JourneyRecoveryController.onPageLoad()
            )
          }

      case _ =>
        logger.warn(
          s"Nothing to delete when removing upload: applicationId=$applicationId, reference=$reference"
        )

        clearUpload(request.userAnswers).map { _ =>
          Redirect(
            routes.UploadFileController.onPageLoad()
          )
        }
    }
  }

def onSubmit(): Action[AnyContent] =
    (identify andThen getData andThen requireData).async { implicit request =>

      implicit val hc: HeaderCarrier =
        HeaderCarrierConverter.fromRequestAndSession(
          request,
          request.session
        )

      (
        request.userAnswers.get(YourFilePage),
        request.userAnswers.get(ClaimApplicationResponseQuery)
      ) match {
        case (None, _) =>
          Future.successful(
            Redirect(
              routes.UploadFileController.onPageLoad()
            )
          )

        case (_, None) =>
          logger.warn(
            "Missing application details when adding a supporting document"
          )

          Future.successful(
            Redirect(
              controllers.routes.JourneyRecoveryController.onPageLoad()
            )
          )

        case (Some(yourFile), Some(_)) if yourFile.fileStatus != FileStatus.Ready =>
          logger.warn(
            s"Attempt to add attachment before upload ${yourFile.uploadId} was ready"
          )

          Future.successful(
            Redirect(
              routes.YourFileController.onPageLoad()
            )
          )

        case (Some(yourFile), Some(application)) =>
          formProvider()
            .bindFromRequest()
            .fold(
              formWithErrors =>
                Future.successful(
                  BadRequest(
                    renderView(
                      yourFile = yourFile,
                      form     = formWithErrors
                    )
                  )
                ),
              description =>
                euVatRefundsService
                  .addUploadedAttachment(
                    applicationId        = application.applicationId,
                    uploadId             = yourFile.uploadId,
                    fileDescription      = description,
                    updateSequenceNumber = application.updateSeqNumber
                  )
                  .flatMap { response =>
                    saveAttachmentResultAndNavigate(
                      updatedSequenceNumber = response.updateSequenceNumber,
                      application           = application,
                      userAnswers           = request.userAnswers
                    )
                  }
            )
      }
    }

  private def saveAttachmentResultAndNavigate(
    updatedSequenceNumber: Int,
    application: ApplicationResponse,
    userAnswers: UserAnswers
  ): Future[Result] = {

    val updatedApplication =
      application.copy(
        updateSeqNumber = updatedSequenceNumber
      )

    for {
      answersWithUpdatedApplication <-
        Future.fromTry(
          userAnswers.set(
            ClaimApplicationResponseQuery,
            updatedApplication
          )
        )

      updatedAnswers <-
        Future.fromTry(
          answersWithUpdatedApplication.remove(
            YourFilePage
          )
        )

      _ <-
        sessionRepository.set(updatedAnswers)

    } yield Redirect(
      navigator.navigateFromYourFilePage()
    )
  }

  private def loadUpload(
    applicationId: Long,
    reference: String,
    userAnswers: UserAnswers
  )(implicit request: RequestHeader): Future[Result] =
    euVatRefundsConnector
      .getUploadSummary(applicationId)
      .flatMap { response =>
        response.uploads
          .find(_.reference == reference) match {
          case None =>
            logger.warn(
              s"No upload was found for application $applicationId and reference $reference"
            )

            Future.successful(
              Redirect(
                routes.UploadFileController.onPageLoad()
              )
            )

          case Some(upload) =>
            handleUpload(
              applicationId = applicationId,
              upload        = upload,
              userAnswers   = userAnswers
            )
        }
      }

  private def handleUpload(
    applicationId: Long,
    upload: UploadSummary,
    userAnswers: UserAnswers
  )(implicit request: RequestHeader): Future[Result] =
    upload.fileStatus match {
      case FileStatus.Failed =>
        logger.warn(
          s"Upload ${upload.uploadId} failed for application $applicationId"
        )

        clearUpload(userAnswers).map { _ =>
          Redirect(
            routes.UploadFileController
              .onPageLoad()
              .url +
              "?errorCode=UploadFailed"
          )
        }

      case FileStatus.AwaitingUpload | FileStatus.Ready =>
        val existingDescription =
          userAnswers
            .get(YourFilePage)
            .filter(_.uploadId == upload.uploadId)
            .flatMap(_.description)

        val yourFile =
          YourFile(
            uploadId    = upload.uploadId,
            reference   = upload.reference,
            filename    = upload.fileName,
            fileStatus  = upload.fileStatus,
            description = existingDescription
          )

        saveAndRender(
          yourFile    = yourFile,
          userAnswers = userAnswers
        )
    }

  private def saveAndRender(
    yourFile: YourFile,
    userAnswers: UserAnswers
  )(implicit request: RequestHeader): Future[Result] =
    for {
      updatedAnswers <-
        Future.fromTry(
          userAnswers.set(
            YourFilePage,
            yourFile
          )
        )

      _ <-
        sessionRepository.set(updatedAnswers)

    } yield {
      Ok(
        renderView(
          yourFile = yourFile,
          form     = formProvider().fill(yourFile.description)
        )
      )
    }

  private def renderView(
    yourFile: YourFile,
    form: play.api.data.Form[Option[String]]
  )(implicit request: RequestHeader) =
    view(
      yourFile = yourFile,
      form     = form,
      statusUrl = routes.YourFileController
        .uploadStatus(yourFile.uploadId)
        .url,
      refreshIntervalSeconds = appConfig.uploadStatusRefreshIntervalSeconds,
      maxPollSeconds         = appConfig.uploadStatusMaxPollSeconds,
      timeoutUrl             = routes.UploadFileController.onPageLoad()
    )

  private def clearUpload(
    userAnswers: UserAnswers
  ): Future[Unit] =
    Future
      .fromTry(
        userAnswers.remove(YourFilePage)
      )
      .flatMap(sessionRepository.set)
      .map(_ => ())

  private def uploadFailureErrorCode(
    failureDetails: Option[FailureDetails]
  ): String =
    failureDetails match {
      case Some(
            FailureDetails(
              FailureReason.Quarantine,
              _
            )
          ) =>
        "Quarantined"

      case Some(
            FailureDetails(
              FailureReason.Rejected,
              _
            )
          ) =>
        "UploadFailed"

      case Some(
            FailureDetails(
              FailureReason.Unknown,
              _
            )
          ) =>
        "UploadFailed"

      case None =>
        "UploadFailed"
    }

  private def uploadFailedUrl(
    failureDetails: Option[FailureDetails]
  ): String = {

    val errorCode =
      uploadFailureErrorCode(failureDetails)

    routes.UploadFileController
      .onPageLoad()
      .url +
      s"?errorCode=$errorCode"
  }

}
