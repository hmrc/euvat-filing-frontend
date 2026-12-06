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

import models.FileStatus
import models.responses.UploadSummary
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsError, JsObject, JsSuccess, Json}

class UploadSummaryResponseSpec extends AnyWordSpec with Matchers {

  private val uploadId =
    "upload-123"

  private val reference =
    "reference-123"

  private val uploadUrl =
    "https://example.com/upload"

  private val fields =
    Map(
      "key"    -> reference,
      "policy" -> "test-policy"
    )

  private val awaitingSummary =
    UploadSummary(
      uploadId   = uploadId,
      reference  = reference,
      fileStatus = FileStatus.AwaitingUpload,
      fileName   = None,
      uploadUrl  = uploadUrl,
      fields     = Some(fields)
    )

  "UploadSummary writes" should {

    "write the mandatory fields" in {
      val json =
        Json.toJson(awaitingSummary)(
          UploadSummary.writes
        )

      (json \ "uploadId").as[String] shouldBe
        uploadId

      (json \ "reference").as[String] shouldBe
        reference

      (json \ "fileStatus").as[String] shouldBe
        "AWAITING_UPLOAD"
    }

    "write uploadUrl and fields when fields are present" in {
      val json =
        Json.toJson(awaitingSummary)(
          UploadSummary.writes
        )

      (json \ "uploadUrl").as[String] shouldBe
        uploadUrl

      (json \ "fields")
        .as[Map[String, String]] shouldBe
        fields
    }

    "omit uploadUrl and fields when fields are absent" in {
      val summary =
        awaitingSummary.copy(
          fields = None
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.writes
        )

      (json \ "uploadUrl").toOption shouldBe None
      (json \ "fields").toOption    shouldBe None
    }

    "write READY status" in {
      val summary =
        awaitingSummary.copy(
          fileStatus = FileStatus.Ready,
          fileName   = Some("invoice.pdf")
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.writes
        )

      (json \ "fileStatus").as[String] shouldBe
        "READY"
    }

    "write FAILED status" in {
      val summary =
        awaitingSummary.copy(
          fileStatus = FileStatus.Failed
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.writes
        )

      (json \ "fileStatus").as[String] shouldBe
        "FAILED"
    }

    "omit fileName because the custom writer does not currently include it" in {
      val summary =
        awaitingSummary.copy(
          fileStatus = FileStatus.Ready,
          fileName   = Some("invoice.pdf")
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.writes
        )

      (json \ "fileName").toOption shouldBe None
    }
  }

  "UploadSummary format" should {

    "write all fields including fileName" in {
      val summary =
        awaitingSummary.copy(
          fileStatus = FileStatus.Ready,
          fileName   = Some("invoice.pdf")
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.format
        )

      (json \ "uploadId").as[String] shouldBe
        uploadId

      (json \ "reference").as[String] shouldBe
        reference

      (json \ "fileStatus").as[String] shouldBe
        "READY"

      (json \ "fileName").as[String] shouldBe
        "invoice.pdf"

      (json \ "uploadUrl").as[String] shouldBe
        uploadUrl

      (json \ "fields")
        .as[Map[String, String]] shouldBe
        fields
    }

    "round trip an AwaitingUpload summary" in {
      val json =
        Json.toJson(awaitingSummary)(
          UploadSummary.format
        )

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe JsSuccess(awaitingSummary)
    }

    "round trip a Ready summary including the file name" in {
      val summary =
        awaitingSummary.copy(
          fileStatus = FileStatus.Ready,
          fileName   = Some("invoice.pdf")
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.format
        )

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe JsSuccess(summary)
    }

    "round trip a Failed summary" in {
      val summary =
        awaitingSummary.copy(
          fileStatus = FileStatus.Failed
        )

      val json =
        Json.toJson(summary)(
          UploadSummary.format
        )

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe JsSuccess(summary)
    }

    "read a summary when optional fields are absent" in {
      val json =
        Json.obj(
          "uploadId"   -> uploadId,
          "reference"  -> reference,
          "fileStatus" -> "AWAITING_UPLOAD",
          "uploadUrl"  -> uploadUrl
        )

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe JsSuccess(
        UploadSummary(
          uploadId   = uploadId,
          reference  = reference,
          fileStatus = FileStatus.AwaitingUpload,
          fileName   = None,
          uploadUrl  = uploadUrl,
          fields     = None
        )
      )
    }

    "fail to read when uploadId is missing" in {
      val json =
        Json
          .toJson(awaitingSummary)(
            UploadSummary.format
          )
          .as[JsObject] -
          "uploadId"

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe a[JsError]
    }

    "fail to read when reference is missing" in {
      val json =
        Json
          .toJson(awaitingSummary)(
            UploadSummary.format
          )
          .as[JsObject] -
          "reference"

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe a[JsError]
    }

    "fail to read when fileStatus is missing" in {
      val json =
        Json
          .toJson(awaitingSummary)(
            UploadSummary.format
          )
          .as[JsObject] -
          "fileStatus"

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe a[JsError]
    }

    "fail to read an unknown fileStatus" in {
      val json =
        Json
          .toJson(awaitingSummary)(
            UploadSummary.format
          )
          .as[JsObject] +
          (
            "fileStatus" ->
              Json.toJson("UNKNOWN")
          )

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe a[JsError]
    }

    "fail to read when uploadUrl is missing" in {
      val json =
        Json
          .toJson(awaitingSummary)(
            UploadSummary.format
          )
          .as[JsObject] -
          "uploadUrl"

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe a[JsError]
    }

    "fail to read when fileName has the wrong type" in {
      val json =
        Json
          .toJson(awaitingSummary)(
            UploadSummary.format
          )
          .as[JsObject] +
          (
            "fileName" ->
              Json.toJson(123)
          )

      json.validate[UploadSummary](
        UploadSummary.format
      ) shouldBe a[JsError]
    }
  }
}
