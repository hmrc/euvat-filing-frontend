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

package models.responses

import models.{FailureDetails, FailureReason, FileStatus}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsError, JsSuccess, Json}

class UploadStatusResponseSpec extends AnyWordSpec with Matchers {

  "UploadStatusResponse format" should {

    "write an AwaitingUpload response without file details" in {
      val response =
        UploadStatusResponse(
          fileStatus = FileStatus.AwaitingUpload
        )

      Json.toJson(response) shouldBe
        Json.obj(
          "fileStatus" -> "AWAITING_UPLOAD"
        )
    }

    "read an AwaitingUpload response without file details" in {
      val json =
        Json.obj(
          "fileStatus" -> "AWAITING_UPLOAD"
        )

      json.validate[UploadStatusResponse] shouldBe
        JsSuccess(
          UploadStatusResponse(
            fileStatus = FileStatus.AwaitingUpload
          )
        )
    }

    "write a Ready response with file details" in {
      val response =
        UploadStatusResponse(
          fileStatus   = FileStatus.Ready,
          fileName     = Some("invoice.pdf"),
          fileMimeType = Some("application/pdf"),
          fileSize     = Some(139886L)
        )

      Json.toJson(response) shouldBe
        Json.obj(
          "fileStatus"   -> "READY",
          "fileName"     -> "invoice.pdf",
          "fileMimeType" -> "application/pdf",
          "fileSize"     -> 139886L
        )
    }

    "read a Ready response with file details" in {
      val json =
        Json.obj(
          "fileStatus"   -> "READY",
          "fileName"     -> "invoice.pdf",
          "fileMimeType" -> "application/pdf",
          "fileSize"     -> 139886L
        )

      json.validate[UploadStatusResponse] shouldBe
        JsSuccess(
          UploadStatusResponse(
            fileStatus   = FileStatus.Ready,
            fileName     = Some("invoice.pdf"),
            fileMimeType = Some("application/pdf"),
            fileSize     = Some(139886L)
          )
        )
    }

    "write a Failed response with failure details" in {
      val failureDetails =
        FailureDetails(
          failureReason = FailureReason.Rejected,
          message       = "MIME type is not allowed"
        )

      val response =
        UploadStatusResponse(
          fileStatus     = FileStatus.Failed,
          failureDetails = Some(failureDetails)
        )

      Json.toJson(response) shouldBe
        Json.obj(
          "fileStatus" -> "FAILED",
          "failureDetails" -> Json.obj(
            "failureReason" -> "REJECTED",
            "message"       -> "MIME type is not allowed"
          )
        )
    }

    "read a Failed response with failure details" in {
      val json =
        Json.obj(
          "fileStatus" -> "FAILED",
          "failureDetails" -> Json.obj(
            "failureReason" -> "REJECTED",
            "message"       -> "MIME type is not allowed"
          )
        )

      json.validate[UploadStatusResponse] shouldBe
        JsSuccess(
          UploadStatusResponse(
            fileStatus = FileStatus.Failed,
            failureDetails = Some(
              FailureDetails(
                failureReason = FailureReason.Rejected,
                message       = "MIME type is not allowed"
              )
            )
          )
        )
    }

    "round trip a Ready response" in {
      val response =
        UploadStatusResponse(
          fileStatus   = FileStatus.Ready,
          fileName     = Some("invoice.pdf"),
          fileMimeType = Some("application/pdf"),
          fileSize     = Some(139886L)
        )

      Json
        .toJson(response)
        .validate[UploadStatusResponse] shouldBe
        JsSuccess(response)
    }

    "round trip a Failed response" in {
      val response =
        UploadStatusResponse(
          fileStatus = FileStatus.Failed,
          failureDetails = Some(
            FailureDetails(
              failureReason = FailureReason.Quarantine,
              message       = "File has been quarantined"
            )
          )
        )

      Json
        .toJson(response)
        .validate[UploadStatusResponse] shouldBe
        JsSuccess(response)
    }

    "read missing optional fields as None" in {
      val json =
        Json.obj(
          "fileStatus" -> "AWAITING_UPLOAD"
        )

      val result =
        json
          .validate[UploadStatusResponse]
          .get

      result.fileStatus shouldBe
        FileStatus.AwaitingUpload

      result.fileName       shouldBe None
      result.fileMimeType   shouldBe None
      result.fileSize       shouldBe None
      result.failureDetails shouldBe None
    }

    "fail to read when fileStatus is missing" in {
      val json =
        Json.obj(
          "fileName" -> "invoice.pdf"
        )

      json.validate[UploadStatusResponse] shouldBe
        a[JsError]
    }

    "fail to read when fileStatus is unknown" in {
      val json =
        Json.obj(
          "fileStatus" -> "UNKNOWN"
        )

      json.validate[UploadStatusResponse] shouldBe
        a[JsError]
    }

    "fail to read when fileStatus has the wrong type" in {
      val json =
        Json.obj(
          "fileStatus" -> 123
        )

      json.validate[UploadStatusResponse] shouldBe
        a[JsError]
    }

    "fail to read when fileSize has the wrong type" in {
      val json =
        Json.obj(
          "fileStatus" -> "READY",
          "fileSize"   -> "139886"
        )

      json.validate[UploadStatusResponse] shouldBe
        a[JsError]
    }

    "fail to read when failureDetails contains an unsupported failure reason" in {
      val json =
        Json.obj(
          "fileStatus" -> "FAILED",
          "failureDetails" -> Json.obj(
            "failureReason" -> "INVALID",
            "message"       -> "Upload failed"
          )
        )

      json.validate[UploadStatusResponse] shouldBe
        a[JsError]
    }
  }
}
