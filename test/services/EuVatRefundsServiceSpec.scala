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

import base.SpecBase
import config.FrontendAppConfig
import connectors.EuVatRefundsConnector
import models.{ApplicationDetails, Attachment, UserAnswers}
import models.requests.*
import models.responses.*
import org.mockito.ArgumentMatchers.*
import org.mockito.ArgumentMatchers.eq as mockitoEq
import org.mockito.Mockito.*
import org.scalatest.concurrent.ScalaFutures
import org.scalatestplus.mockito.MockitoSugar
import com.typesafe.config.ConfigFactory
import play.api.Configuration
import queries.UpdateSequenceNumberQuery
import repositories.SessionRepository
import uk.gov.hmrc.http.HeaderCarrier

import java.time.LocalDateTime
import scala.concurrent.{ExecutionContext, Future}

class EuVatRefundsServiceSpec extends SpecBase with MockitoSugar with ScalaFutures {

  implicit val ec: ExecutionContext = ExecutionContext.global
  implicit val hc: HeaderCarrier = HeaderCarrier()

  val mockConnector: EuVatRefundsConnector = mock[EuVatRefundsConnector]
  val mockConfig: FrontendAppConfig = mock[FrontendAppConfig]
  val service = new EuVatRefundsService(mockConnector, mockConfig, mockSessionRepository)

  "EuVatRefundsService.retrieveTraderKnownFacts" - {
    val expected = TraderKnownFactsResponse(
      vatRegNumber = 123,
      traderName   = Some("ABC GmbH"),
      tradeClass   = Some("49200")
    )

    "should retrieve existing details from Cache first" in {
      when(mockConnector.retrieveTradersKnownFacts()(any()))
        .thenReturn(Future.successful(expected))

      val result = service.retrieveTraderKnownFacts()(any()).futureValue
      result mustEqual expected
    }
  }

  "EuVatRefundsService.submitApplication" - {
    val applicationId = 123L

    "should delegate the submission request to the connector" in {
      val response = SubmitApplicationResponse("App123", LocalDateTime.of(2026, 4, 22, 0, 0), 2)
      when(mockConnector.submitApplication(mockitoEq(applicationId))(any[HeaderCarrier]()))
        .thenReturn(Future.successful(response))
      when(mockSessionRepository.set(any[UserAnswers])).thenReturn(Future.successful(true))

      service.submitApplication(applicationId, emptyUserAnswers)(hc).futureValue mustEqual response
      verify(mockSessionRepository).set(
        org.mockito.ArgumentMatchers.argThat { (saved: UserAnswers) =>
          saved.get(UpdateSequenceNumberQuery).contains(response.updateSequenceNumber)
        }
      )
    }

    "should propagate a submission failure" in {
      val failure = new RuntimeException("Submission failed")
      when(mockConnector.submitApplication(mockitoEq(applicationId))(any[HeaderCarrier]()))
        .thenReturn(Future.failed(failure))

      service.submitApplication(applicationId, emptyUserAnswers)(hc).failed.futureValue mustEqual failure
      verify(mockSessionRepository, never()).set(any[UserAnswers])
    }

  }

  "EuVatRefundsService.getLatestApplications" - {

    val request = LatestApplicationRequest(
      applicantVatRegNumber = "123456789",
      refundingCountry      = Some("LV"),
      startDate             = Some(LocalDateTime.of(2025, 2, 1, 0, 0)),
      endDate               = Some(LocalDateTime.of(2025, 5, 31, 0, 0)),
      representativeId      = Some("rep123"),
      maxNumber             = 10,
      orderBy               = None,
      sortOrder             = None,
      startAt               = None
    )

    val expectedResponse = LatestApplicationResponse(
      applications     = List.empty,
      totalApplication = 0
    )

    "should return latest applications from the connector" in {
      when(mockConnector.getLatestApplications(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = service.getLatestApplications(request)(hc).futureValue
      result mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.getLatestApplications(any())(any()))
        .thenReturn(Future.failed(failure))

      val result = service.getLatestApplications(request)

      whenReady(result.failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getApplicationDetails" - {

    val applicationId = 1L

    val expectedResponse = ApplicationDetailsResponse(
      applicationDetails = List(
        ApplicationDetails(
          applicationId              = applicationId,
          applicationNumber          = None,
          refundingCountryCode       = None,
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
          updateSeqNumber            = 1,
          applicationStatus          = None,
          submissionStatus           = None
        )
      )
    )

    "should return applicationDetails from the connector" in {
      when(mockConnector.getApplicationDetails(mockitoEq(applicationId))(any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = service.getApplicationDetails(applicationId)(hc).futureValue
      result mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.getApplicationDetails(any())(any()))
        .thenReturn(Future.failed(failure))

      val result = service.getApplicationDetails(applicationId)(hc)

      whenReady(result.failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getSupplierVrnCount" - {

    val request = SupplierVrnCountRequest(
      applicationId = 133,
      itemNumber    = 4,
      vatNumber     = "500000881",
      invoiceNumber = "a444"
    )

    val expectedResponse = SupplierVrnCountResponse(duplicateCount = 1)

    "should return the supplier VRN count from the connector" in {
      when(mockConnector.getSupplierVrnCount(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = service.getSupplierVrnCount(request)(hc).futureValue
      result mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.getSupplierVrnCount(any())(any()))
        .thenReturn(Future.failed(failure))

      val result = service.getSupplierVrnCount(request)

      whenReady(result.failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.deleteApplication" - {

    "should delegate to connector and return Unit" in {
      val req = models.requests.DeleteApplicationRequest(123L, 1)
      when(mockConnector.deleteApplication(any())(any())).thenReturn(Future.successful(()))

      service.deleteApplication(req)(hc).futureValue mustEqual ()
      verify(mockConnector).deleteApplication(req)(hc)
    }

    "should propagate connector failures" in {
      val req = models.requests.DeleteApplicationRequest(123L, 1)
      val failure = new RuntimeException("boom")
      when(mockConnector.deleteApplication(any())(any())).thenReturn(Future.failed(failure))

      val result = service.deleteApplication(req)
      whenReady(result.failed) { ex =>
        ex mustEqual failure
      }
    }

  }

  "EuVatRefundsService.addPurchase" - {

    val request = AddPurchaseRequest(
      applicationId               = 123456,
      goodsDescriptionCategory    = "1",
      goodsDescriptionText        = Some("Fuel"),
      goodsDescriptionSubCategory = None,
      simplifiedInvoiceIndicator  = None,
      supplierName                = None,
      supplierAddress1            = None,
      supplierAddress2            = None,
      supplierAddress3            = None,
      supplierVatRegNumber        = None,
      supplierTaxIdentifier       = None,
      invoiceDate                 = None,
      invoiceNumber               = None,
      currencyCode                = None,
      taxableAmount               = None,
      vatAmount                   = None,
      deductibleVatAmount         = None,
      updateSequenceNumber        = 1
    )

    val expectedResponse = AddPurchaseResponse(itemNumber = 4, updateSequenceNumber = 1)

    "should return the add purchase response from the connector" in {
      when(mockConnector.addPurchase(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.addPurchase(request)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.addPurchase(any())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.addPurchase(request).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.addImport" - {

    val request = AddImportRequest(
      applicationId            = 123456,
      goodsDescriptionCategory = "1",
      updateSequenceNumber     = 1
    )

    val expectedResponse = AddImportResponse(itemNumber = 4, updateSequenceNumber = 1)

    "should return the add import response from the connector" in {
      when(mockConnector.addImport(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.addImport(request)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.addImport(any())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.addImport(request).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.updatePurchase" - {

    val updateRequest = models.requests.UpdatePurchaseRequest(
      applicationId               = 123L,
      itemNumber                  = 1,
      goodsDescriptionCategory    = "1.2",
      goodsDescriptionSubCategory = None,
      goodsDescriptionText        = Some("Fuel"),
      simplifiedInvoiceIndicator  = Some("true"),
      supplierName                = Some("Supplier"),
      supplierAddress1            = None,
      supplierAddress2            = None,
      supplierAddress3            = None,
      supplierVatRegNumber        = None,
      supplierTaxIdentifier       = None,
      invoiceDate                 = None,
      invoiceNumber               = None,
      currencyCode                = None,
      taxableAmount               = None,
      vatAmount                   = None,
      deductibleVatAmount         = None,
      updateSequenceNumber        = 1
    )

    val expectedResponse = models.responses.UpdatePurchaseResponse(updateSequenceNumber = 42)

    "should return the update purchase response from the connector" in {
      when(mockConnector.updatePurchase(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.updatePurchase(updateRequest)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.updatePurchase(any())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.updatePurchase(updateRequest).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.updateImport" - {
    val updateRequest = UpdateImportDetailsRequest(
      applicationId               = 123L,
      itemNumber                  = 4,
      goodsDescriptionCategory    = "10",
      goodsDescriptionSubCategory = Some("10.4.1"),
      goodsDescriptionText        = Some("Equipment"),
      hasSadReferenceNumber       = Some("true"),
      sadReferenceNumber          = Some("SAD123456789"),
      referenceInformation        = None,
      supplierName                = Some("Supplier"),
      supplierAddressLine1        = Some("1 High Street"),
      supplierAddressLine2        = None,
      supplierAddressLine3        = None,
      supplierCountryCode         = Some("GB"),
      issuingDate                 = Some(LocalDateTime.of(2026, 5, 14, 0, 0)),
      currencyCode                = Some("EUR"),
      taxableAmount               = Some(BigDecimal(1000)),
      vatAmount                   = Some(BigDecimal(99)),
      deductibleVatAmount         = Some(BigDecimal(40)),
      updateSequenceNumber        = 2
    )
    val expectedResponse = UpdateImportDetailsResponse(updateSequenceNumber = 3)

    "should return the update import response from the connector" in {
      when(mockConnector.updateImport(any())(any())).thenReturn(Future.successful(expectedResponse))

      service.updateImport(updateRequest)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.updateImport(any())(any())).thenReturn(Future.failed(failure))

      whenReady(service.updateImport(updateRequest).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getPurchaseDetails" - {

    val expectedResponse = PurchaseDetailsResponse(
      goodsDescriptionCategory    = "1",
      goodsDescriptionSubCategory = Some("1.2"),
      goodsDescriptionText        = Some("Fuel"),
      simplifiedInvoiceIndicator  = Some("false"),
      supplierName                = Some("Supplier"),
      supplierAddressLine1        = Some("Line 1"),
      supplierAddressLine2        = None,
      supplierAddressLine3        = None,
      supplierVatNumber           = Some("FR123"),
      supplierTaxIdentifier       = None,
      invoiceDate                 = None,
      invoiceNumber               = Some("INV-1"),
      currencyCode                = Some("EUR"),
      taxableAmount               = Some(BigDecimal(100)),
      vatAmount                   = Some(BigDecimal(20)),
      deductibleVatAmount         = Some(BigDecimal(10)),
      updateSequenceNumber        = 1
    )

    "should return purchase details from the connector" in {
      when(mockConnector.getPurchaseDetails(org.mockito.ArgumentMatchers.eq(123L), org.mockito.ArgumentMatchers.eq(4))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.getPurchaseDetails(123L, 4)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getPurchaseDetails(org.mockito.ArgumentMatchers.eq(123L), org.mockito.ArgumentMatchers.eq(4))(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.getPurchaseDetails(123L, 4).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getImportDetails" - {
    val expectedResponse = ImportDetailsResponse(
      applicationId               = 123L,
      itemNumber                  = 4,
      issuingDate                 = Some(LocalDateTime.of(2026, 5, 14, 0, 0)),
      supplierName                = Some("Supplier"),
      supplierAddressLine1        = Some("1 High Street"),
      supplierAddressLine2        = None,
      supplierAddressLine3        = None,
      supplierCountryCode         = Some("GB"),
      goodsDescriptionCategory    = "10",
      goodsDescriptionSubCategory = None,
      goodsDescriptionText        = Some("Equipment"),
      hasSadReferenceNumber       = Some("false"),
      sadReferenceNumber          = None,
      referenceInformation        = Some("Document"),
      currencyCode                = Some("EUR"),
      taxableAmount               = Some(BigDecimal(1000)),
      vatAmount                   = Some(BigDecimal(99)),
      deductibleVatAmount         = Some(BigDecimal(40)),
      updateSequenceNumber        = 2
    )

    "should return the saved import from the connector" in {
      when(mockConnector.getImportDetails(any(), any())(any())).thenReturn(Future.successful(expectedResponse))

      service.getImportDetails(123L, 4)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getImportDetails(any(), any())(any())).thenReturn(Future.failed(failure))

      whenReady(service.getImportDetails(123L, 4).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getSupplierTaxIdentifierCount" - {

    val request = SupplierTaxIdentifierCountRequest(applicationId = 123L, itemNumber = 1, taxIdentifier = "TAX123", invoiceNumber = "INV1")
    val expectedResponse = SupplierTaxIdentifierCountResponse(duplicateCount = 0)

    "should return the response from the connector" in {
      when(mockConnector.getSupplierTaxIdentifierCount(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.getSupplierTaxIdentifierCount(request)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.getSupplierTaxIdentifierCount(any())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.getSupplierTaxIdentifierCount(request).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.updateApplicationDetails" - {

    val request = UpdateApplicationDetailsRequest(
      applicationId              = 133,
      applicationLanguage        = "en",
      refundingCountry           = "LV",
      periodStartDate            = LocalDateTime.of(2011, 6, 1, 0, 0),
      periodEndDate              = LocalDateTime.of(2011, 10, 31, 23, 59, 59),
      applicantEmailAddress      = "test@hotmail.com",
      applicantPhoneNumber       = None,
      representativeCountry      = None,
      representativeEmailAddress = None,
      representativePhoneNumber  = None,
      bankAccountOwnerName       = None,
      bankAccountOwnerType       = None,
      ibanCode                   = None,
      bicCode                    = None,
      bankAccountCurrencyCode    = None,
      businessActivityCode2      = None,
      businessActivityCode3      = None,
      cipherText                 = None,
      encryptionStatus           = None,
      updateSequenceNumber       = 30
    )

    val expectedResponse = UpdateApplicationDetailsResponse(updateSequenceNumber = 32)

    "should return the update application details response from the connector" in {
      when(mockConnector.updateApplicationDetails(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.updateApplicationDetails(request)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.updateApplicationDetails(any())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.updateApplicationDetails(request).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getSadReferenceCount" - {

    val request = SadReferenceCountRequest(
      applicationId      = 133,
      itemNumber         = 4,
      sadReferenceNumber = "500000881"
    )

    val expectedResponse = SadReferenceCountResponse(duplicateCount = 1)

    "should return the SAD reference count from the connector" in {
      when(mockConnector.getSadReferenceCount(any())(any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = service.getSadReferenceCount(request)(hc).futureValue
      result mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.getSadReferenceCount(any())(any()))
        .thenReturn(Future.failed(failure))

      val result = service.getSadReferenceCount(request)

      whenReady(result.failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getReferenceInfoCount" - {
    val itemNumber = 3
    val applicationId = 123
    val request = ReferenceInfoCountRequest(applicationId, itemNumber)

    "should return reference information count when connector succeeds" in {
      val response = ReferenceInfoCountResponse(2)
      when(mockConnector.getReferenceInfoCount(request)(hc))
        .thenReturn(Future.successful(response))

      val result = service.getReferenceInfoCount(request).futureValue

      result mustEqual response
    }

    "should propagate error when connector fails" in {
      val exception = RuntimeException("Connector error")
      when(mockConnector.getReferenceInfoCount(any[ReferenceInfoCountRequest]())(any[HeaderCarrier]()))
        .thenReturn(Future.failed(exception))

      val result = service.getReferenceInfoCount(request).failed.futureValue

      result mustEqual exception
    }
  }

  "EuVatRefundsService.createUploadTracking" - {

    val expectedResponse = CreateUploadTrackingResponse(
      reference = "ref-123",
      uploadUrl = "https://upscan.example/upload",
      fields    = Map("key" -> "ref-123")
    )

    "should return the upload details from the connector" in {
      when(mockConnector.createUploadTracking(mockitoEq(133L), mockitoEq(1048576L))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.createUploadTracking(133L, 1048576L)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")

      when(mockConnector.createUploadTracking(any[Long](), any[Long]())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.createUploadTracking(133L, 1048576L).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getAllAttachments" - {
    val request = GetAllAttachmentsRequest(applicationId = 111)
    val expected = GetAllAttachmentsResponse(List(Attachment(1, Some("a.pdf"), Some("pdf"), None, Some(1825))), 1)

    "must return the response from the connector" in {
      when(mockConnector.getAllAttachments(any())(any())).thenReturn(Future.successful(expected))

      service.getAllAttachments(request).futureValue mustEqual expected
    }

    "must propagate failures from the connector" in {
      when(mockConnector.getAllAttachments(any())(any())).thenReturn(Future.failed(new RuntimeException("boom")))

      service.getAllAttachments(request).failed.futureValue mustBe a[RuntimeException]
    }
  }

  "EuVatRefundsService.getFullAttachmentDetails" - {
    val expectedResponse = GetFullAttachmentDetailsResponse(
      attachmentNumber     = 4,
      fileName             = Some("test.pdf"),
      fileType             = Some("pdf"),
      fileDescription      = Some("pdf file attached"),
      fileSize             = Some(596),
      fileContent          = Some("dGVzdCBmaWxlIGNvbnRlbnQ="),
      updateSequenceNumber = 10
    )

    "should return the full attachment details from the connector" in {
      when(mockConnector.getFullAttachmentDetails(mockitoEq(123L), mockitoEq(4))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.getFullAttachmentDetails(123L, 4)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getFullAttachmentDetails(any(), any())(any()))
        .thenReturn(Future.failed(failure))

      whenReady(service.getFullAttachmentDetails(123L, 4).failed) { ex =>
        ex mustEqual failure
      }
    }
  }

  "EuVatRefundsService.getApplicationCounts" - {
    val applicationId = 123L
    val expectedResponse = ApplicationCountsResponse(purchaseCount = 2, importCount = 3, attachmentCount = 4)

    "should return application counts from the connector" in {
      when(mockConnector.getApplicationCounts(mockitoEq(applicationId))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.getApplicationCounts(applicationId)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getApplicationCounts(mockitoEq(applicationId))(any()))
        .thenReturn(Future.failed(failure))

      service.getApplicationCounts(applicationId)(hc).failed.futureValue mustBe failure
    }
  }

  "EuVatRefundsService.addUploadedAttachment" - {

    val applicationId =
      133L

    val uploadId =
      "upload-123"

    val fileDescription =
      Some("Supporting invoice")

    val updateSequenceNumber =
      4

    val expectedResponse =
      AddAttachmentResponse(
        attachmentNumber     = 2,
        updateSequenceNumber = 5
      )

    "should build the CompleteUploadRequest and return the connector response" in {
      val expectedRequest =
        CompleteUploadRequest(
          fileDescription      = fileDescription,
          updateSequenceNumber = updateSequenceNumber
        )

      when(
        mockConnector.addUploadedAttachment(
          mockitoEq(applicationId),
          mockitoEq(uploadId),
          mockitoEq(expectedRequest)
        )(
          any[HeaderCarrier]()
        )
      ).thenReturn(
        Future.successful(expectedResponse)
      )

      val result =
        service
          .addUploadedAttachment(
            applicationId        = applicationId,
            uploadId             = uploadId,
            fileDescription      = fileDescription,
            updateSequenceNumber = updateSequenceNumber
          )(hc)
          .futureValue

      result mustEqual expectedResponse

      verify(mockConnector).addUploadedAttachment(
        applicationId,
        uploadId,
        expectedRequest
      )(hc)
    }

    "should pass None when the file description is absent" in {
      val expectedRequest =
        CompleteUploadRequest(
          fileDescription      = None,
          updateSequenceNumber = updateSequenceNumber
        )

      when(
        mockConnector.addUploadedAttachment(
          mockitoEq(applicationId),
          mockitoEq(uploadId),
          mockitoEq(expectedRequest)
        )(
          any[HeaderCarrier]()
        )
      ).thenReturn(
        Future.successful(expectedResponse)
      )

      val result =
        service
          .addUploadedAttachment(
            applicationId        = applicationId,
            uploadId             = uploadId,
            fileDescription      = None,
            updateSequenceNumber = updateSequenceNumber
          )(hc)
          .futureValue

      result mustEqual expectedResponse

      verify(mockConnector).addUploadedAttachment(
        applicationId,
        uploadId,
        expectedRequest
      )(hc)
    }

    "should use the supplied update sequence number" in {
      val sequenceNumber =
        17

      val expectedRequest =
        CompleteUploadRequest(
          fileDescription      = fileDescription,
          updateSequenceNumber = sequenceNumber
        )

      when(
        mockConnector.addUploadedAttachment(
          mockitoEq(applicationId),
          mockitoEq(uploadId),
          mockitoEq(expectedRequest)
        )(
          any[HeaderCarrier]()
        )
      ).thenReturn(
        Future.successful(expectedResponse)
      )

      service
        .addUploadedAttachment(
          applicationId        = applicationId,
          uploadId             = uploadId,
          fileDescription      = fileDescription,
          updateSequenceNumber = sequenceNumber
        )(hc)
        .futureValue mustEqual expectedResponse

      verify(mockConnector).addUploadedAttachment(
        applicationId,
        uploadId,
        expectedRequest
      )(hc)
    }

    "should propagate an exception from the connector" in {
      val failure =
        new RuntimeException(
          "Failed to add uploaded attachment"
        )

      when(
        mockConnector.addUploadedAttachment(
          any[Long](),
          any[String](),
          any[CompleteUploadRequest]()
        )(
          any[HeaderCarrier]()
        )
      ).thenReturn(
        Future.failed(failure)
      )

      val thrown =
        service
          .addUploadedAttachment(
            applicationId        = applicationId,
            uploadId             = uploadId,
            fileDescription      = fileDescription,
            updateSequenceNumber = updateSequenceNumber
          )(hc)
          .failed
          .futureValue

      thrown mustEqual failure
    }
  }

  "EuVatRefundsService.getAttachmentDetails" - {
    val userAnswers = emptyUserAnswers

    val expectedResponse = AttachmentDetailsResponse(
      attachmentNumber     = 11,
      fileName             = Some("test.pdf"),
      fileType             = Some("pdf"),
      fileDescription      = Some("pdf file attached"),
      fileSize             = Some(42),
      updateSequenceNumber = 10
    )

    "should return the attachment details from the connector and update updateSequenceNumber in session repo" in {
      when(mockConnector.getAttachmentDetails(any(), any())(any())).thenReturn(Future.successful(expectedResponse))

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      service.getAttachmentDetails(123L, 11, userAnswers)(hc).futureValue mustEqual expectedResponse

      verify(mockSessionRepository).set(
        org.mockito.ArgumentMatchers.argThat { (saved: UserAnswers) =>
          saved.get(UpdateSequenceNumberQuery).contains(expectedResponse.updateSequenceNumber)
        }
      )

    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getAttachmentDetails(any(), any())(any())).thenReturn(Future.failed(failure))

      whenReady(service.getAttachmentDetails(123L, 11, userAnswers).failed) { ex =>
        ex mustEqual failure
      }

      verify(mockSessionRepository, never()).set(any[UserAnswers])
    }
  }

  "EuVatRefundsService.deleteAttachment" - {
    val userAnswers = emptyUserAnswers

    val request = DeleteAttachmentRequest(applicationId = 123L, attachmentNumber = 5, updateSequenceNumber = 9)
    val expectedResponse = DeleteAttachmentResponse(updateSequenceNumber = 10)

    "should update session repo updateSequenceNumber returning from the connector and return ()" in {
      when(mockConnector.deleteAttachment(any())(any())).thenReturn(Future.successful(expectedResponse))

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      service.deleteAttachment(request, userAnswers)(hc).futureValue mustEqual ()

      verify(mockSessionRepository).set(
        org.mockito.ArgumentMatchers.argThat { (saved: UserAnswers) =>
          saved.get(UpdateSequenceNumberQuery).contains(expectedResponse.updateSequenceNumber)
        }
      )
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.deleteAttachment(any())(any())).thenReturn(Future.failed(failure))

      whenReady(service.deleteAttachment(request, userAnswers).failed) { ex =>
        ex mustEqual failure
      }

      verify(mockSessionRepository, never()).set(any[UserAnswers])
    }
  }

  "EuVatRefundsService.getSubmissionDateTime" - {
    val applicationId = 123L
    val expectedResponse = SubmissionDateTimeResponse(LocalDateTime.of(2026, 4, 22, 0, 0))

    "should return the submission date and time from the connector" in {
      when(mockConnector.getSubmissionDateTime(mockitoEq(applicationId))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.getSubmissionDateTime(applicationId)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getSubmissionDateTime(mockitoEq(applicationId))(any()))
        .thenReturn(Future.failed(failure))

      service.getSubmissionDateTime(applicationId)(hc).failed.futureValue mustBe failure
    }
  }

  "EuVatRefundsService.deleteUpload" - {
    "should delete the upload through the connector" in {
      when(mockConnector.deleteUpload(mockitoEq(133L), mockitoEq("ref-123"))(any())).thenReturn(Future.unit)

      service.deleteUpload(133L, "ref-123")(hc).futureValue mustEqual ()
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.deleteUpload(any[Long](), any())(any())).thenReturn(Future.failed(failure))

      service.deleteUpload(133L, "ref-123").failed.futureValue mustEqual failure
    }
  }

  "EuVatRefundsService.amendApplication" - {
    val request = AmendApplicationRequest(applicationId = 404L, updateSequenceNumber = 4)
    val expectedResponse = AmendApplicationResponse(newApplicationId = 405L, newUpdateSequenceNum = 1)

    "should return the amendment from the connector" in {
      when(mockConnector.amendApplication(mockitoEq(request))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.amendApplication(request)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.amendApplication(any())(any()))
        .thenReturn(Future.failed(failure))

      service.amendApplication(request)(hc).failed.futureValue mustEqual failure
    }
  }

  "EuVatRefundsService.getApplicationHeader" - {
    val applicationId = 133L
    val expectedResponse = GetApplicationHeaderResponse(
      ApplicationHeader(
        applicationId        = 133L,
        applicationNumber    = Some("XI0000000000815664"),
        refundingCountryCode = Some("BG"),
        periodStartDate      = Some(LocalDateTime.of(2026, 1, 1, 0, 0)),
        periodEndDate        = Some(LocalDateTime.of(2026, 12, 1, 0, 0)),
        applicationStatus    = Some("D"),
        applicationVersion   = Some(LocalDateTime.of(2026, 12, 1, 0, 0)),
        submissionStatus     = Some("S"),
        updateSequenceNumber = Some(32)
      )
    )

    "should return the submission date and time from the connector" in {
      when(mockConnector.getApplicationHeader(mockitoEq(applicationId))(any()))
        .thenReturn(Future.successful(expectedResponse))

      service.getApplicationHeader(applicationId)(hc).futureValue mustEqual expectedResponse
    }

    "should propagate an exception from the connector" in {
      val failure = new RuntimeException("Connector failed")
      when(mockConnector.getApplicationHeader(mockitoEq(applicationId))(any()))
        .thenReturn(Future.failed(failure))

      service.getApplicationHeader(applicationId)(hc).failed.futureValue mustBe failure
    }
  }

}
