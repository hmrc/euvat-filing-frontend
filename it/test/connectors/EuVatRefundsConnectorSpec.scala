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

package connectors

import models.requests.*
import models.responses.*
import models.{ApplicationDetails, Attachment, EncryptionStatus, FileStatus, PurchaseImport}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as mockitoEq}
import org.mockito.Mockito.*
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatest.{BeforeAndAfterEach, LoneElement}
import org.scalatestplus.mockito.MockitoSugar
import play.api.libs.json.{JsValue, Json}
import uk.gov.hmrc.http.*
import uk.gov.hmrc.http.client.{HttpClientV2, RequestBuilder}
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig
import utils.AesEncryption

import java.time.LocalDateTime
import scala.concurrent.{ExecutionContext, Future}

class EuVatRefundsConnectorSpec extends AnyWordSpec with Matchers with MockitoSugar with ScalaFutures with BeforeAndAfterEach with LoneElement {

  implicit val ec: ExecutionContext = ExecutionContext.global
  implicit val hc: HeaderCarrier = HeaderCarrier()

  val mockHttp: HttpClientV2 = mock[HttpClientV2]
  val mockRequestBuilder: RequestBuilder = mock[RequestBuilder]
  val mockConfig: ServicesConfig = mock[ServicesConfig]
  val mockAesEncryptionProvider: AesEncryption = mock[AesEncryption]
  val baseUrl = "http://localhost:9000/euvat-refunds"

  when(mockConfig.baseUrl("euvat-refunds")).thenReturn("http://localhost:9000")

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockHttp, mockRequestBuilder, mockAesEncryptionProvider)
  }

  val connector = new EuVatRefundsConnector(mockConfig, mockHttp, mockAesEncryptionProvider)

  "EuVatRefundsConnector.retrieveTradersKnownFacts" should {

    "call the correct URL and return the expected response" in {
      val expected = TraderKnownFactsResponse(
        vatRegNumber = 123,
        traderName   = Some("ABC GmbH"),
        tradeClass   = Some("49200")
      )
      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[TraderKnownFactsResponse](any(), any()))
        .thenReturn(Future.successful(expected))

      val result = connector.retrieveTradersKnownFacts().futureValue
      result shouldBe expected

      verify(mockHttp).get(url"$baseUrl/traders/get-known-facts")
      verify(mockRequestBuilder).execute[TraderKnownFactsResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[TraderKnownFactsResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.retrieveTradersKnownFacts()
      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getLatestApplications" should {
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

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[LatestApplicationResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getLatestApplications(request).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/get-latest-application")
      verify(mockRequestBuilder).execute[LatestApplicationResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[LatestApplicationResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.getLatestApplications(request)

      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getApplicationDetails" should {

    val applicationId = 1L
    val unEncryptedApplicationDetails = ApplicationDetails(
      applicationId              = 1L,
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
      ibanCode                   = Some("plain IBAN code"),
      bicCode                    = Some("plain BIC code"),
      bankAccountCurrencyCode    = Some("GBP"),
      businessActivityCode1      = None,
      businessActivityCode2      = None,
      businessActivityCode3      = None,
      messageId                  = None,
      correlationId              = None,
      cipherText                 = Option("plain cipherText"),
      encryptionStatus           = Some(EncryptionStatus.M.toString),
      updateSeqNumber            = 2,
      applicationStatus          = None,
      submissionStatus           = None
    )

    "call the correct URL and return correct response" in {
      val backendResponse = ApplicationDetailsResponse(applicationDetails = List(unEncryptedApplicationDetails))

      when(mockHttp.get(mockitoEq(url"$baseUrl/get-application-details/$applicationId"))(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ApplicationDetailsResponse](any(), any()))
        .thenReturn(Future.successful(backendResponse))

      val result = connector.getApplicationDetails(applicationId).futureValue

      result shouldBe backendResponse
      verifyNoInteractions(mockAesEncryptionProvider)
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("Backend error")

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ApplicationDetailsResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.getApplicationDetails(applicationId)

      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getSupplierVrnCount" should {
    val request = SupplierVrnCountRequest(
      applicationId = 133,
      itemNumber    = 4,
      vatNumber     = "500000881",
      invoiceNumber = "a444"
    )
    val expectedResponse = SupplierVrnCountResponse(duplicateCount = 1)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[SupplierVrnCountResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getSupplierVrnCount(request).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/get-supplier-vrn-count")
      verify(mockRequestBuilder).execute[SupplierVrnCountResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[SupplierVrnCountResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.getSupplierVrnCount(request)

      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.addPurchase" should {
    val request = AddPurchaseRequest(
      applicationId            = 123456,
      goodsDescriptionCategory = "1",
      goodsDescriptionText     = Some("Fuel"),
      updateSequenceNumber     = 1
    )

    val expectedResponse = AddPurchaseResponse(itemNumber = 4, updateSequenceNumber = 1)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[AddPurchaseResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.addPurchase(request).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/add-purchase")
      verify(mockRequestBuilder).execute[AddPurchaseResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[AddPurchaseResponse](any(), any()))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      whenReady(connector.addPurchase(request).failed) { ex =>
        ex shouldBe a[RuntimeException]
      }
    }

  }

  "EuVatRefundsConnector.addImport" should {

    val request = AddImportRequest(
      applicationId            = 123456,
      goodsDescriptionCategory = "1",
      goodsDescriptionText     = Some("Fuel"),
      updateSequenceNumber     = 1
    )

    val expectedResponse = AddImportResponse(itemNumber = 4, updateSequenceNumber = 1)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[AddImportResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.addImport(request).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/add-import")
      verify(mockRequestBuilder).execute[AddImportResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[AddImportResponse](any(), any()))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      whenReady(connector.addImport(request).failed) { ex =>
        ex shouldBe a[RuntimeException]
      }
    }

  }

  "EuVatRefundsConnector.getSupplierTaxIdentifierCount" should {
    val requestPayload = SupplierTaxIdentifierCountRequest(applicationId = 123L, itemNumber = 1, taxIdentifier = "TAX123", invoiceNumber = "INV1")
    val expectedResponse = SupplierTaxIdentifierCountResponse(duplicateCount = 2)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[SupplierTaxIdentifierCountResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getSupplierTaxIdentifierCount(requestPayload).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/get-supplier-taxIdentifier-count")
      verify(mockRequestBuilder).execute[SupplierTaxIdentifierCountResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[SupplierTaxIdentifierCountResponse](any(), any()))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      whenReady(connector.getSupplierTaxIdentifierCount(requestPayload).failed) { ex =>
        ex shouldBe a[RuntimeException]
      }
    }
  }

  "EuVatRefundsConnector.updatePurchase" should {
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

    val expectedResponse = UpdatePurchaseResponse(updateSequenceNumber = 42)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.put(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[UpdatePurchaseResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.updatePurchase(updateRequest).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).put(url"$baseUrl/update-purchase-details")
      verify(mockRequestBuilder).execute[UpdatePurchaseResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.put(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[UpdatePurchaseResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.updatePurchase(updateRequest)

      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }

    "EuVatRefundsConnector.getPurchaseDetails" should {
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

      "call the correct URL and return the expected response" in {
        reset(mockHttp, mockRequestBuilder)

        when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
        when(mockRequestBuilder.execute[PurchaseDetailsResponse](any(), any()))
          .thenReturn(Future.successful(expectedResponse))

        val result = connector.getPurchaseDetails(123L, 4).futureValue

        result shouldBe expectedResponse

        verify(mockHttp).get(url"$baseUrl/get-purchase-details/123/4")
        verify(mockRequestBuilder).execute[PurchaseDetailsResponse](any(), any())
      }

      "propagate failures from the HTTP client" in {
        val failure = new RuntimeException("boom")

        when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
        when(mockRequestBuilder.execute[PurchaseDetailsResponse](any(), any()))
          .thenReturn(Future.failed(failure))

        whenReady(connector.getPurchaseDetails(123L, 4).failed) { ex =>
          ex shouldBe failure
        }
      }
    }
  }

  "EuVatRefundsConnector.getPurchaseImportList" should {
    val requestPayload = PurchaseImportListRequest(applicationId = 123)
    val expectedResponse = PurchaseImportListResponse(
      totalVatClaims = BigDecimal(334),
      totalItems     = 2,
      purchaseImportList = List(
        PurchaseImport(
          itemNumber                  = 123,
          itemType                    = "P",
          goodsDescriptionCategory    = "1",
          goodsDescriptionSubCategory = Some("1.2.3"),
          currencyCode                = Some("EU"),
          taxableAmount               = BigDecimal(300),
          vatAmount                   = BigDecimal(200),
          deductibleVatAmount         = BigDecimal(100)
        ),
        PurchaseImport(
          itemNumber                  = 456,
          itemType                    = "I",
          goodsDescriptionCategory    = "7",
          goodsDescriptionSubCategory = Some("7.9"),
          currencyCode                = Some("EU"),
          taxableAmount               = BigDecimal(456),
          vatAmount                   = BigDecimal(345),
          deductibleVatAmount         = BigDecimal(234)
        )
      )
    )

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[PurchaseImportListResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getPurchaseImportList(requestPayload).futureValue
      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/get-purchases-and-imports")
      verify(mockRequestBuilder).execute[PurchaseImportListResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[PurchaseImportListResponse](any(), any()))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      whenReady(connector.getPurchaseImportList(requestPayload).failed) { ex =>
        ex shouldBe a[RuntimeException]
      }
    }
  }

  "EuVatRefundsConnector.getImportDetails" should {

    "call the item details URL and return the import details response" in {
      reset(mockHttp, mockRequestBuilder)
      val expectedResponse = ImportDetailsResponse(
        applicationId               = 123,
        itemNumber                  = 4,
        issuingDate                 = Some(java.time.LocalDateTime.of(2026, 10, 21, 0, 0)),
        supplierName                = Some("Supplier"),
        supplierAddressLine1        = Some("Address line 1"),
        supplierAddressLine2        = None,
        supplierAddressLine3        = None,
        supplierCountryCode         = Some("FR"),
        goodsDescriptionCategory    = "1",
        currencyCode                = Some("EUR"),
        taxableAmount               = Some(BigDecimal(300)),
        vatAmount                   = Some(BigDecimal(200)),
        deductibleVatAmount         = Some(BigDecimal(100)),
        hasSadReferenceNumber       = Some("false"),
        sadReferenceNumber          = None,
        referenceInformation        = None,
        goodsDescriptionText        = Some("Import details"),
        goodsDescriptionSubCategory = Some("1.2.3"),
        updateSequenceNumber        = 7
      )

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ImportDetailsResponse](any(), any())).thenReturn(Future.successful(expectedResponse))

      connector.getImportDetails(123, 4).futureValue shouldBe expectedResponse
      verify(mockHttp).get(url"$baseUrl/get-import-details/123/4")
      verify(mockRequestBuilder).execute[ImportDetailsResponse](any(), any())
    }
  }

  "EuVatRefundsConnector.getPurchaseDetails" should {

    "call the item details URL and return the purchase details response" in {
      reset(mockHttp, mockRequestBuilder)
      val expectedResponse = PurchaseDetailsResponse(
        goodsDescriptionCategory    = "1",
        goodsDescriptionSubCategory = Some("1.2.3"),
        goodsDescriptionText        = Some("Purchase details"),
        simplifiedInvoiceIndicator  = Some("false"),
        supplierName                = Some("Supplier"),
        supplierAddressLine1        = Some("Address line 1"),
        supplierAddressLine2        = Some("Address line 2"),
        supplierAddressLine3        = Some("Address line 3"),
        supplierVatNumber           = Some("VAT123"),
        supplierTaxIdentifier       = Some("TAX123"),
        invoiceDate                 = Some(java.time.LocalDateTime.of(2026, 10, 21, 0, 0)),
        invoiceNumber               = Some("INV123"),
        currencyCode                = Some("EUR"),
        taxableAmount               = Some(BigDecimal(300)),
        vatAmount                   = Some(BigDecimal(200)),
        deductibleVatAmount         = Some(BigDecimal(100)),
        updateSequenceNumber        = 7
      )

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[PurchaseDetailsResponse](any(), any())).thenReturn(Future.successful(expectedResponse))

      connector.getPurchaseDetails(123, 4).futureValue shouldBe expectedResponse
      verify(mockHttp).get(url"$baseUrl/get-purchase-details/123/4")
      verify(mockRequestBuilder).execute[PurchaseDetailsResponse](any(), any())
    }
  }

  "EuVatRefundsConnector.deleteApplication" should {

    "call the delete endpoint with JSON body and return Unit" in {
      reset(mockHttp, mockRequestBuilder)
      val req = DeleteApplicationRequest(123L, 1)

      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)

      doReturn(mockRequestBuilder).when(mockRequestBuilder).withBody(any[JsValue]())(any(), any(), any())
      doReturn(Future.successful(())).when(mockRequestBuilder).execute[Unit](any(), any())

      val result: Unit = connector.deleteApplication(req).futureValue

      result shouldBe ()

      verify(mockHttp).delete(url"$baseUrl/delete-application")
      val bodyCaptor: ArgumentCaptor[JsValue] = ArgumentCaptor.forClass(classOf[JsValue])
      verify(mockRequestBuilder).withBody(bodyCaptor.capture())(any(), any(), any())
      bodyCaptor.getValue shouldBe Json.toJson(req)
      verify(mockRequestBuilder).execute[Unit](any(), any())
    }
  }

  "EuVatRefundsConnector.deletePurchase" should {

    "call the purchase delete endpoint with the JSON body and return the sequence number" in {
      reset(mockHttp, mockRequestBuilder)
      val request = DeleteItemRequest(applicationId = 123, itemNumber = 4, updateSequenceNumber = 7)
      val response = DeleteItemResponse(updateSequenceNumber = 8)

      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)
      doReturn(mockRequestBuilder).when(mockRequestBuilder).withBody(any[JsValue]())(any(), any(), any())
      doReturn(Future.successful(response)).when(mockRequestBuilder).execute[DeleteItemResponse](any(), any())

      connector.deletePurchase(request).futureValue shouldBe response
      verify(mockHttp).delete(url"$baseUrl/delete-purchase")
      val bodyCaptor: ArgumentCaptor[JsValue] = ArgumentCaptor.forClass(classOf[JsValue])
      verify(mockRequestBuilder).withBody(bodyCaptor.capture())(any(), any(), any())
      bodyCaptor.getValue shouldBe Json.toJson(request)
      verify(mockRequestBuilder).execute[DeleteItemResponse](any(), any())
    }
  }

  "EuVatRefundsConnector.deleteImport" should {

    "call the import delete endpoint with the JSON body and return the sequence number" in {
      reset(mockHttp, mockRequestBuilder)
      val request = DeleteItemRequest(applicationId = 123, itemNumber = 5, updateSequenceNumber = 9)
      val response = DeleteItemResponse(updateSequenceNumber = 10)

      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)
      doReturn(mockRequestBuilder).when(mockRequestBuilder).withBody(any[JsValue]())(any(), any(), any())
      doReturn(Future.successful(response)).when(mockRequestBuilder).execute[DeleteItemResponse](any(), any())

      connector.deleteImport(request).futureValue shouldBe response
      verify(mockHttp).delete(url"$baseUrl/delete-import")
      val bodyCaptor: ArgumentCaptor[JsValue] = ArgumentCaptor.forClass(classOf[JsValue])
      verify(mockRequestBuilder).withBody(bodyCaptor.capture())(any(), any(), any())
      bodyCaptor.getValue shouldBe Json.toJson(request)
      verify(mockRequestBuilder).execute[DeleteItemResponse](any(), any())
    }
  }

  "EuVatRefundsConnector.updateApplicationDetails" should {

    val updateRequest = UpdateApplicationDetailsRequest(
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

    "call the correct URL and return the expected response when encryptionStatus = None" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.put(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[UpdateApplicationDetailsResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.updateApplicationDetails(updateRequest).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).put(url"$baseUrl/update-application-details")
      verify(mockRequestBuilder).execute[UpdateApplicationDetailsResponse](any(), any())
    }

    "call the correct URL, encrypt bank details and return the expected response when encryptionStatus = M" in {
      val requestWithEncryptionStatusM = updateRequest.copy(
        ibanCode         = Some("plain IBAN code"),
        bicCode          = Some("plain BIC code"),
        cipherText       = Some("plain cipherText"),
        encryptionStatus = Some(EncryptionStatus.M.toString)
      )

      when(mockAesEncryptionProvider.encrypt("plain IBAN code")).thenReturn("encrypted IBAN code")
      when(mockAesEncryptionProvider.encrypt("plain BIC code")).thenReturn("encrypted BIC code")
      when(mockAesEncryptionProvider.knownCipherText).thenReturn("encrypted cipherText")
      when(mockHttp.put(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[UpdateApplicationDetailsResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.updateApplicationDetails(requestWithEncryptionStatusM).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).put(url"$baseUrl/update-application-details")
      verify(mockRequestBuilder).execute[UpdateApplicationDetailsResponse](any(), any())
      verify(mockAesEncryptionProvider).encrypt("plain IBAN code")
      verify(mockAesEncryptionProvider).encrypt("plain BIC code")
      verify(mockAesEncryptionProvider).knownCipherText
    }

    "call the correct URL, but NOT encrypt bank details and return the expected response when encryptionStatus = E" in {
      val requestWithEncryptionStatusE = updateRequest.copy(
        ibanCode         = Some("encrypted IBAN code"),
        bicCode          = Some("encrypted BIC code"),
        cipherText       = Some("encrypted cipherText"),
        encryptionStatus = Some(EncryptionStatus.E.toString)
      )

      val failure = the[Exception] thrownBy connector.updateApplicationDetails(requestWithEncryptionStatusE).futureValue

      failure.getMessage should include("Failed to update application request")
    }

    "propagate failures from the HTTP client" in {
      val requestWithEncryptionStatusM = updateRequest.copy(
        ibanCode         = Some("plain IBAN code"),
        bicCode          = Some("plain BIC code"),
        cipherText       = Some("plain cipherText"),
        encryptionStatus = Some(EncryptionStatus.M.toString)
      )

      val failure = new RuntimeException("boom")

      when(mockAesEncryptionProvider.encrypt("plain IBAN code")).thenReturn("encrypted IBAN code")
      when(mockAesEncryptionProvider.encrypt("plain BIC code")).thenReturn("encrypted BIC code")
      when(mockAesEncryptionProvider.knownCipherText).thenReturn("encrypted cipherText")

      when(mockHttp.put(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[UpdateApplicationDetailsResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.updateApplicationDetails(requestWithEncryptionStatusM)

      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getSadReferenceCount" should {
    val request = SadReferenceCountRequest(
      applicationId      = 133,
      itemNumber         = 4,
      sadReferenceNumber = "12345"
    )
    val expectedResponse = SadReferenceCountResponse(duplicateCount = 1)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[SadReferenceCountResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getSadReferenceCount(request).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/get-sad-reference-count")
      verify(mockRequestBuilder).execute[SadReferenceCountResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[SadReferenceCountResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.getSadReferenceCount(request)

      whenReady(result.failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getReferenceInfoCount" should {
    val itemNumber = 3
    val applicationId = 123L
    val url = url"$baseUrl/get-reference-information-count"
    val request = ReferenceInfoCountRequest(applicationId, itemNumber)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      val expectedResponse = ReferenceInfoCountResponse(2)

      when(mockHttp.post(url)(hc)).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any[ExecutionContext]())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ReferenceInfoCountRequest](any(), any[ExecutionContext]()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getReferenceInfoCount(request).futureValue

      result shouldBe expectedResponse
    }

    "propagate failures from the HTTP client" in {
      reset(mockHttp, mockRequestBuilder)
      val failure = new RuntimeException("failure")

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ReferenceInfoCountRequest](any(), any()))
        .thenReturn(Future.failed(failure))

      val result = connector.getReferenceInfoCount(request)

      result.failed.futureValue shouldBe failure
    }
  }

  "EuVatRefundsConnector.createUploadTracking" should {
    val expectedResponse = CreateUploadTrackingResponse(
      reference = "ref-123",
      uploadUrl = "https://upscan.example/upload",
      fields    = Map("key" -> "ref-123")
    )

    "call the correct URL with the maximum file size and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[CreateUploadTrackingResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      connector.createUploadTracking(133L, 1048576L).futureValue shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/133/create-upload-tracking?maximumFileSize=1048576")
      verify(mockRequestBuilder).execute[CreateUploadTrackingResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      reset(mockHttp, mockRequestBuilder)
      val failure = UpstreamErrorResponse("No application found", 404)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[CreateUploadTrackingResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      whenReady(connector.createUploadTracking(133L, 1048576L).failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getAllAttachments" should {
    val requestPayload = GetAllAttachmentsRequest(
      applicationId = 111,
      orderBy       = Some(0),
      sortOrder     = Some("ASC"),
      startAt       = Some(0),
      maxNumber     = Some(10)
    )
    val expectedResponse = GetAllAttachmentsResponse(
      attachments      = List(Attachment(1, Some("hotel-invoice.pdf"), Some("pdf"), Some("Hotel invoice"), Some(1825))),
      totalAttachments = 1
    )

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[GetAllAttachmentsResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getAllAttachments(requestPayload).futureValue
      result shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/get-all-attachments")
      verify(mockRequestBuilder).execute[GetAllAttachmentsResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[GetAllAttachmentsResponse](any(), any()))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      whenReady(connector.getAllAttachments(requestPayload).failed) { ex =>
        ex shouldBe a[RuntimeException]
      }
    }
  }

  "EuVatRefundsConnector.getAttachmentDetails" should {

    "call the attachment details URL and return the attachment details response" in {
      reset(mockHttp, mockRequestBuilder)
      val expectedResponse = AttachmentDetailsResponse(
        attachmentNumber     = 11,
        fileName             = Some("test.pdf"),
        fileType             = Some("pdf"),
        fileDescription      = Some("pdf file attached"),
        fileSize             = Some(42),
        updateSequenceNumber = 10
      )

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[PurchaseDetailsResponse](any(), any())).thenReturn(Future.successful(expectedResponse))

      connector.getAttachmentDetails(123L, 11).futureValue shouldBe expectedResponse
      verify(mockHttp).get(url"$baseUrl/get-attachment-details/123/11")
      verify(mockRequestBuilder).execute[AttachmentDetailsResponse](any(), any())
    }
  }

  "EuVatRefundsConnector.deleteAttachment" should {

    "call the Attachment delete endpoint with the JSON body and return the sequence number" in {
      reset(mockHttp, mockRequestBuilder)
      val request = DeleteAttachmentRequest(applicationId = 123L, attachmentNumber = 5, updateSequenceNumber = 9)
      val response = DeleteAttachmentResponse(updateSequenceNumber = 10)

      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)
      doReturn(mockRequestBuilder).when(mockRequestBuilder).withBody(any[JsValue]())(any(), any(), any())
      doReturn(Future.successful(response)).when(mockRequestBuilder).execute[DeleteAttachmentResponse](any(), any())

      connector.deleteAttachment(request).futureValue shouldBe response
      verify(mockHttp).delete(url"$baseUrl/delete-attachment")
      val bodyCaptor: ArgumentCaptor[JsValue] = ArgumentCaptor.forClass(classOf[JsValue])
      verify(mockRequestBuilder).withBody(bodyCaptor.capture())(any(), any(), any())
      bodyCaptor.getValue shouldBe Json.toJson(request)
      verify(mockRequestBuilder).execute[DeleteAttachmentResponse](any(), any())
    }
  }

  "EuVatRefundsConnector.getFullAttachmentDetails" should {
    val expectedResponse = GetFullAttachmentDetailsResponse(
      attachmentNumber     = 4,
      fileName             = Some("test.pdf"),
      fileType             = Some("pdf"),
      fileDescription      = Some("pdf file attached"),
      fileSize             = Some(596),
      fileContent          = Some("dGVzdCBmaWxlIGNvbnRlbnQ="),
      updateSequenceNumber = 10
    )

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[GetFullAttachmentDetailsResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getFullAttachmentDetails(123L, 4).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).get(url"$baseUrl/get-full-attachment-details/123/4")
      verify(mockRequestBuilder).execute[GetFullAttachmentDetailsResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[GetFullAttachmentDetailsResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      whenReady(connector.getFullAttachmentDetails(123L, 4).failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getApplicationCounts" should {
    val applicationId = 123L
    val expectedResponse = ApplicationCountsResponse(purchaseCount = 2, importCount = 3, attachmentCount = 4)

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ApplicationCountsResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getApplicationCounts(applicationId).futureValue

      result shouldBe expectedResponse
      verify(mockHttp).get(url"$baseUrl/get-application-counts/$applicationId")
      verify(mockRequestBuilder).execute[ApplicationCountsResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[ApplicationCountsResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      whenReady(connector.getApplicationCounts(applicationId).failed) { ex =>
        ex shouldBe failure
      }
    }

    "EuVatRefundsConnector.getSubmissionDateTime" should {
      val applicationId = 123L
      val expectedResponse = SubmissionDateTimeResponse(LocalDateTime.of(2026, 4, 22, 0, 0))

      "call the correct URL and return the expected response" in {
        reset(mockHttp, mockRequestBuilder)

        when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
        when(mockRequestBuilder.execute[SubmissionDateTimeResponse](any(), any()))
          .thenReturn(Future.successful(expectedResponse))

        val result = connector.getSubmissionDateTime(applicationId).futureValue

        result shouldBe expectedResponse
        verify(mockHttp).get(url"$baseUrl/get-submission-datetime/$applicationId")
        verify(mockRequestBuilder).execute[SubmissionDateTimeResponse](any(), any())
      }

      "propagate failures from the HTTP client" in {
        val failure = new RuntimeException("boom")

        when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
        when(mockRequestBuilder.execute[SubmissionDateTimeResponse](any(), any()))
          .thenReturn(Future.failed(failure))

        whenReady(connector.getSubmissionDateTime(applicationId).failed) { ex =>
          ex shouldBe failure
        }
      }
    }
  }

  "EuVatRefundsConnector.getUploadSummary" should {
    val expectedResponse = UploadSummaryResponse(
      applicationId = 133L,
      uploads = Seq(
        UploadSummary("upload-1",
                      "ref-123",
                      FileStatus.AwaitingUpload,
                      Some("test.jpg"),
                      "https://upscan.example/upload",
                      Some(Map("key" -> "ref-123"))
                     )
      )
    )

    "call the correct URL and return the upload summary" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[Option[UploadSummaryResponse]](any(), any()))
        .thenReturn(Future.successful(Some(expectedResponse)))

      connector.getUploadSummary(133L).futureValue shouldBe Some(expectedResponse)

      verify(mockHttp).get(url"$baseUrl/133/get-upload-results")
      verify(mockRequestBuilder).execute[Option[UploadSummaryResponse]](any(), any())
    }

    "propagate failures from the HTTP client" in {
      reset(mockHttp, mockRequestBuilder)
      val failure = UpstreamErrorResponse("Service error", 500)

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[Option[UploadSummaryResponse]](any(), any()))
        .thenReturn(Future.failed(failure))

      whenReady(connector.getUploadSummary(133L).failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getUploadStatus" should {
    val uploadId = "upload-123"

    "call the correct URL and return an AwaitingUpload response" in {
      val expectedResponse =
        UploadStatusResponse(
          fileStatus     = FileStatus.AwaitingUpload,
          fileName       = None,
          fileMimeType   = None,
          fileSize       = None,
          failureDetails = None
        )

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)

      when(mockRequestBuilder.execute[UploadStatusResponse](any(), any())).thenReturn(Future.successful(expectedResponse))

      val result = connector.getUploadStatus(uploadId).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).get(url"$baseUrl/$uploadId/upload-status")

      verify(mockRequestBuilder).execute[UploadStatusResponse](any(), any())
    }

    "return file metadata when the upload is Ready" in {
      val expectedResponse =
        UploadStatusResponse(
          fileStatus     = FileStatus.Ready,
          fileName       = Some("invoice.pdf"),
          fileMimeType   = Some("application/pdf"),
          fileSize       = Some(139886L),
          failureDetails = None
        )

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)

      when(mockRequestBuilder.execute[UploadStatusResponse](any(), any())).thenReturn(Future.successful(expectedResponse))

      val result = connector.getUploadStatus(uploadId).futureValue

      result shouldBe expectedResponse
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("Failed to retrieve upload status")

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)

      when(mockRequestBuilder.execute[UploadStatusResponse](any(), any())).thenReturn(Future.failed(failure))

      val thrown = connector.getUploadStatus(uploadId).failed.futureValue

      thrown shouldBe failure
    }
  }
  "EuVatRefundsConnector.addUploadedAttachment" should {

    val applicationId =
      133L

    val uploadId =
      "upload-123"

    val request =
      CompleteUploadRequest(
        fileDescription      = Some("Supporting invoice"),
        updateSequenceNumber = 4
      )

    val expectedResponse =
      AddAttachmentResponse(
        attachmentNumber     = 2,
        updateSequenceNumber = 5
      )

    "call the correct URL with the request body and return the AddAttachmentResponse" in {
      when(
        mockHttp.post(any())(any())
      ).thenReturn(
        mockRequestBuilder
      )

      when(
        mockRequestBuilder
          .withBody(any())(
            any(),
            any(),
            any()
          )
      ).thenReturn(
        mockRequestBuilder
      )

      when(
        mockRequestBuilder
          .execute[AddAttachmentResponse](
            any(),
            any()
          )
      ).thenReturn(
        Future.successful(expectedResponse)
      )

      val result =
        connector
          .addUploadedAttachment(
            applicationId = applicationId,
            uploadId      = uploadId,
            request       = request
          )
          .futureValue

      result shouldBe expectedResponse

      verify(mockHttp)
        .post(
          url"$baseUrl/$applicationId/uploads/$uploadId/add-attachment"
        )

      val bodyCaptor =
        ArgumentCaptor.forClass(
          classOf[JsValue]
        )

      verify(mockRequestBuilder)
        .withBody(
          bodyCaptor.capture()
        )(
          any(),
          any(),
          any()
        )

      bodyCaptor.getValue shouldBe
        Json.toJson(request)

      verify(mockRequestBuilder)
        .execute[AddAttachmentResponse](
          any(),
          any()
        )
    }

    "send an absent file description when no description was supplied" in {
      val requestWithoutDescription =
        request.copy(
          fileDescription = None
        )

      when(
        mockHttp.post(any())(any())
      ).thenReturn(
        mockRequestBuilder
      )

      when(
        mockRequestBuilder
          .withBody(any())(
            any(),
            any(),
            any()
          )
      ).thenReturn(
        mockRequestBuilder
      )

      when(
        mockRequestBuilder
          .execute[AddAttachmentResponse](
            any(),
            any()
          )
      ).thenReturn(
        Future.successful(expectedResponse)
      )

      connector
        .addUploadedAttachment(
          applicationId,
          uploadId,
          requestWithoutDescription
        )
        .futureValue shouldBe expectedResponse

      val bodyCaptor =
        ArgumentCaptor.forClass(
          classOf[JsValue]
        )

      verify(mockRequestBuilder)
        .withBody(
          bodyCaptor.capture()
        )(
          any(),
          any(),
          any()
        )

      bodyCaptor.getValue shouldBe
        Json.toJson(requestWithoutDescription)
    }

    "propagate failures from the HTTP client" in {
      val failure =
        new RuntimeException(
          "Failed to add uploaded attachment"
        )

      when(
        mockHttp.post(any())(any())
      ).thenReturn(
        mockRequestBuilder
      )

      when(
        mockRequestBuilder
          .withBody(any())(
            any(),
            any(),
            any()
          )
      ).thenReturn(
        mockRequestBuilder
      )

      when(
        mockRequestBuilder
          .execute[AddAttachmentResponse](
            any(),
            any()
          )
      ).thenReturn(
        Future.failed(failure)
      )

      val thrown =
        connector
          .addUploadedAttachment(
            applicationId,
            uploadId,
            request
          )
          .failed
          .futureValue

      thrown shouldBe failure
    }
  }
  "EuVatRefundsConnector.deleteUpload" should {

    "call the correct URL and succeed when the upload is deleted" in {
      reset(mockHttp, mockRequestBuilder)
      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[HttpResponse](any(), any())).thenReturn(Future.successful(HttpResponse(204, "")))

      connector.deleteUpload(133L, "ref-123").futureValue shouldBe ()

      verify(mockHttp).delete(url"$baseUrl/133/delete-upload/ref-123")
    }

    "succeed when the upload is already gone" in {
      reset(mockHttp, mockRequestBuilder)
      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[HttpResponse](any(), any())).thenReturn(Future.successful(HttpResponse(404, "")))

      connector.deleteUpload(133L, "ref-123").futureValue shouldBe ()
    }

    "fail when the backend returns an error" in {
      reset(mockHttp, mockRequestBuilder)
      when(mockHttp.delete(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[HttpResponse](any(), any())).thenReturn(Future.successful(HttpResponse(500, "")))

      connector.deleteUpload(133L, "ref-123").failed.futureValue shouldBe an[UpstreamErrorResponse]
    }
  }

  "EuVatRefundsConnector.amendApplication" should {
    val request = AmendApplicationRequest(applicationId = 404L, updateSequenceNumber = 4)
    val expectedResponse = AmendApplicationResponse(newApplicationId = 405L, newUpdateSequenceNum = 1)

    "call the correct URL with the JSON body and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[AmendApplicationResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      connector.amendApplication(request).futureValue shouldBe expectedResponse

      verify(mockHttp).post(url"$baseUrl/amend-application")
      val bodyCaptor: ArgumentCaptor[JsValue] = ArgumentCaptor.forClass(classOf[JsValue])
      verify(mockRequestBuilder).withBody(bodyCaptor.capture())(any(), any(), any())
      bodyCaptor.getValue shouldBe Json.toJson(request)
      verify(mockRequestBuilder).execute[AmendApplicationResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      reset(mockHttp, mockRequestBuilder)
      val failure = UpstreamErrorResponse("Failed to amend application", 500)

      when(mockHttp.post(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[AmendApplicationResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      whenReady(connector.amendApplication(request).failed) { ex =>
        ex shouldBe failure
      }
    }
  }

  "EuVatRefundsConnector.getApplicationHeader" should {
    val expectedResponse: GetApplicationHeaderResponse = GetApplicationHeaderResponse(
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

    "call the correct URL and return the expected response" in {
      reset(mockHttp, mockRequestBuilder)

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[GetApplicationHeaderResponse](any(), any()))
        .thenReturn(Future.successful(expectedResponse))

      val result = connector.getApplicationHeader(133L).futureValue

      result shouldBe expectedResponse

      verify(mockHttp).get(url"$baseUrl/get-application-header/133")
      verify(mockRequestBuilder).execute[GetApplicationHeaderResponse](any(), any())
    }

    "propagate failures from the HTTP client" in {
      val failure = new RuntimeException("boom")

      when(mockHttp.get(any())(any())).thenReturn(mockRequestBuilder)
      when(mockRequestBuilder.execute[GetApplicationHeaderResponse](any(), any()))
        .thenReturn(Future.failed(failure))

      whenReady(connector.getApplicationHeader(133L).failed) { ex =>
        ex shouldBe failure
      }
    }
  }

}
