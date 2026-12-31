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

package services

import config.FrontendAppConfig
import connectors.EuVatRefundsConnector
import models.UserAnswers
import models.requests.*
import models.responses.*
import play.api.Logging
import queries.UpdateSequenceNumberQuery
import repositories.SessionRepository
import uk.gov.hmrc.http.{HeaderCarrier, HttpResponse}

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class EuVatRefundsService @Inject() (euVatRefundsConnector: EuVatRefundsConnector, config: FrontendAppConfig, sessionRepository: SessionRepository)(
  implicit ec: ExecutionContext
) extends Logging {
  def retrieveTraderKnownFacts()(implicit hc: HeaderCarrier): Future[TraderKnownFactsResponse] = {
    euVatRefundsConnector.retrieveTradersKnownFacts()
  }

  def getLatestApplications(latestApplicationRequest: LatestApplicationRequest)(implicit hc: HeaderCarrier): Future[LatestApplicationResponse] = {
    euVatRefundsConnector.getLatestApplications(latestApplicationRequest)
  }

  def createApplication(appRequest: ApplicationRequest)(implicit hc: HeaderCarrier): Future[ApplicationResponse] = {
    euVatRefundsConnector.createApplication(appRequest)
  }

  def submitApplication(applicationId: Long, userAnswers: UserAnswers)(implicit hc: HeaderCarrier): Future[SubmitApplicationResponse] =
    for {
      response <- euVatRefundsConnector.submitApplication(applicationId)
      _        <- setAndSaveUpdateSequenceNumber(userAnswers, response.updateSequenceNumber)
    } yield response

  def addPurchase(request: AddPurchaseRequest)(implicit hc: HeaderCarrier): Future[AddPurchaseResponse] =
    euVatRefundsConnector.addPurchase(request)

  def addImport(request: AddImportRequest)(implicit hc: HeaderCarrier): Future[AddImportResponse] =
    euVatRefundsConnector.addImport(request)

  def updatePurchase(request: UpdatePurchaseRequest)(implicit hc: HeaderCarrier): Future[UpdatePurchaseResponse] =
    euVatRefundsConnector.updatePurchase(request)

  def updateImport(request: UpdateImportDetailsRequest)(implicit hc: HeaderCarrier): Future[UpdateImportDetailsResponse] =
    euVatRefundsConnector.updateImport(request)

  def deleteApplication(request: models.requests.DeleteApplicationRequest)(implicit hc: HeaderCarrier): Future[HttpResponse] =
    euVatRefundsConnector.deleteApplication(request)

  def getSupplierTaxIdentifierCount(request: SupplierTaxIdentifierCountRequest)(implicit
    hc: HeaderCarrier
  ): Future[SupplierTaxIdentifierCountResponse] =
    euVatRefundsConnector.getSupplierTaxIdentifierCount(request)

  def getSupplierVrnCount(request: SupplierVrnCountRequest)(implicit hc: HeaderCarrier): Future[SupplierVrnCountResponse] = {
    euVatRefundsConnector.getSupplierVrnCount(request)
  }

  def getPurchaseImportList(request: PurchaseImportListRequest)(implicit hc: HeaderCarrier): Future[PurchaseImportListResponse] = {
    euVatRefundsConnector.getPurchaseImportList(request)
  }

  def getAllAttachments(request: GetAllAttachmentsRequest)(implicit hc: HeaderCarrier): Future[GetAllAttachmentsResponse] = {
    euVatRefundsConnector.getAllAttachments(request)
  }

  def getFullAttachmentDetails(applicationId: Long, attachmentNumber: Int)(implicit hc: HeaderCarrier): Future[GetFullAttachmentDetailsResponse] =
    euVatRefundsConnector.getFullAttachmentDetails(applicationId, attachmentNumber)

  def getImportDetails(applicationId: Long, itemNumber: Int)(implicit hc: HeaderCarrier): Future[ImportDetailsResponse] =
    euVatRefundsConnector.getImportDetails(applicationId, itemNumber)

  def getPurchaseDetails(applicationId: Long, itemNumber: Int)(implicit hc: HeaderCarrier): Future[PurchaseDetailsResponse] =
    euVatRefundsConnector.getPurchaseDetails(applicationId, itemNumber)

  def deletePurchase(request: DeleteItemRequest)(implicit hc: HeaderCarrier): Future[DeleteItemResponse] =
    euVatRefundsConnector.deletePurchase(request)

  def deleteImport(request: DeleteItemRequest)(implicit hc: HeaderCarrier): Future[DeleteItemResponse] =
    euVatRefundsConnector.deleteImport(request)

  def updateApplicationDetails(request: UpdateApplicationDetailsRequest)(implicit hc: HeaderCarrier): Future[UpdateApplicationDetailsResponse] =
    euVatRefundsConnector.updateApplicationDetails(request)

  def getApplicationDetails(applicationId: Long)(implicit hc: HeaderCarrier): Future[ApplicationDetailsResponse] =
    euVatRefundsConnector.getApplicationDetails(applicationId)

  def getSadReferenceCount(request: SadReferenceCountRequest)(implicit hc: HeaderCarrier): Future[SadReferenceCountResponse] = {
    euVatRefundsConnector.getSadReferenceCount(request)
  }

  def getReferenceInfoCount(request: ReferenceInfoCountRequest)(implicit headerCarrier: HeaderCarrier): Future[ReferenceInfoCountResponse] =
    euVatRefundsConnector.getReferenceInfoCount(request)

  def createUploadTracking(applicationId: Long, maximumFileSize: Long)(implicit hc: HeaderCarrier): Future[CreateUploadTrackingResponse] =
    euVatRefundsConnector.createUploadTracking(applicationId, maximumFileSize)

  def addUploadedAttachment(
    applicationId: Long,
    uploadId: String,
    fileDescription: Option[String],
    updateSequenceNumber: Int
  )(implicit hc: HeaderCarrier): Future[AddAttachmentResponse] =
    euVatRefundsConnector.addUploadedAttachment(
      applicationId = applicationId,
      uploadId      = uploadId,
      request = CompleteUploadRequest(
        fileDescription      = fileDescription,
        updateSequenceNumber = updateSequenceNumber
      )
    )

  def getApplicationCounts(applicationId: Long)(implicit hc: HeaderCarrier): Future[ApplicationCountsResponse] =
    euVatRefundsConnector.getApplicationCounts(applicationId)

  def getAttachmentDetails(applicationId: Long, attachmentNumber: Int, userAnswers: UserAnswers)(implicit
    hc: HeaderCarrier
  ): Future[AttachmentDetailsResponse] = {
    for {
      response <- euVatRefundsConnector.getAttachmentDetails(applicationId, attachmentNumber)
      _        <- setAndSaveUpdateSequenceNumber(userAnswers = userAnswers, updateSequenceNumber = response.updateSequenceNumber)
    } yield response
  }

  def deleteAttachment(request: DeleteAttachmentRequest, userAnswers: UserAnswers)(implicit hc: HeaderCarrier): Future[Unit] = {
    for {
      response <- euVatRefundsConnector.deleteAttachment(request)
      _        <- setAndSaveUpdateSequenceNumber(userAnswers = userAnswers, updateSequenceNumber = response.updateSequenceNumber)
    } yield ()
  }

  private def setAndSaveUpdateSequenceNumber(userAnswers: UserAnswers, updateSequenceNumber: Int): Future[Unit] = {
    for {
      updated <- Future.fromTry(userAnswers.set(UpdateSequenceNumberQuery, updateSequenceNumber))
      _       <- sessionRepository.set(updated)
    } yield ()
  }

  def getSubmissionDateTime(applicationId: Long)(implicit hc: HeaderCarrier): Future[SubmissionDateTimeResponse] =
    euVatRefundsConnector.getSubmissionDateTime(applicationId)

  def deleteUpload(applicationId: Long, reference: String)(implicit hc: HeaderCarrier): Future[Unit] =
    euVatRefundsConnector.deleteUpload(applicationId, reference)

  def getUploadSummary(applicationId: Long)(implicit hc: HeaderCarrier): Future[Option[UploadSummaryResponse]] =
    euVatRefundsConnector.getUploadSummary(applicationId)

  def amendApplication(request: AmendApplicationRequest)(implicit hc: HeaderCarrier): Future[AmendApplicationResponse] =
    euVatRefundsConnector.amendApplication(request)

  def getApplicationHeader(applicationId: Long)(implicit hc: HeaderCarrier): Future[GetApplicationHeaderResponse] =
    euVatRefundsConnector.getApplicationHeader(applicationId)

}
