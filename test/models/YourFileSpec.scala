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

package models

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsError, JsObject, JsSuccess, Json}

class YourFileSpec
  extends AnyWordSpec
    with Matchers {

  private val yourFile =
    YourFile(
      uploadId    = "upload-123",
      reference   = "reference-123",
      filename    = Some("invoice.pdf"),
      fileStatus  = FileStatus.Ready,
      description = Some("Supporting invoice")
    )

  "YourFile format" should {

    "write YourFile to JSON" in {
      Json.toJson(yourFile) shouldBe Json.obj(
        "uploadId"    -> "upload-123",
        "reference"   -> "reference-123",
        "filename"    -> "invoice.pdf",
        "fileStatus"  -> "READY",
        "description" -> "Supporting invoice"
      )
    }

    "read YourFile from JSON" in {
      val json =
        Json.obj(
          "uploadId"    -> "upload-123",
          "reference"   -> "reference-123",
          "filename"    -> "invoice.pdf",
          "fileStatus"  -> "READY",
          "description" -> "Supporting invoice"
        )

      json.validate[YourFile] shouldBe
        JsSuccess(yourFile)
    }

    "round trip a Ready file" in {
      Json
        .toJson(yourFile)
        .validate[YourFile] shouldBe
        JsSuccess(yourFile)
    }

    "round trip an AwaitingUpload file without a filename or description" in {
      val awaitingFile =
        YourFile(
          uploadId    = "upload-123",
          reference   = "reference-123",
          filename    = None,
          fileStatus  = FileStatus.AwaitingUpload,
          description = None
        )

      Json
        .toJson(awaitingFile)
        .validate[YourFile] shouldBe
        JsSuccess(awaitingFile)
    }

    "read missing optional fields as None" in {
      val json =
        Json.obj(
          "uploadId"   -> "upload-123",
          "reference"  -> "reference-123",
          "fileStatus" -> "AWAITING_UPLOAD"
        )

      json.validate[YourFile] shouldBe
        JsSuccess(
          YourFile(
            uploadId    = "upload-123",
            reference   = "reference-123",
            filename    = None,
            fileStatus  = FileStatus.AwaitingUpload,
            description = None
          )
        )
    }

    "fail to read when uploadId is missing" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] -
          "uploadId"

      json.validate[YourFile] shouldBe
        a[JsError]
    }

    "fail to read when reference is missing" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] -
          "reference"

      json.validate[YourFile] shouldBe
        a[JsError]
    }

    "fail to read when fileStatus is missing" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] -
          "fileStatus"

      json.validate[YourFile] shouldBe
        a[JsError]
    }

    "fail to read an unknown file status" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] +
          (
            "fileStatus" ->
              Json.toJson("UNKNOWN")
            )

      json.validate[YourFile] shouldBe
        a[JsError]
    }

    "fail to read when uploadId has the wrong type" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] +
          (
            "uploadId" ->
              Json.toJson(123)
            )

      json.validate[YourFile] shouldBe
        a[JsError]
    }

    "fail to read when filename has the wrong type" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] +
          (
            "filename" ->
              Json.toJson(123)
            )

      json.validate[YourFile] shouldBe
        a[JsError]
    }

    "fail to read when description has the wrong type" in {
      val json =
        Json
          .toJson(yourFile)
          .as[JsObject] +
          (
            "description" ->
              Json.toJson(123)
            )

      json.validate[YourFile] shouldBe
        a[JsError]
    }
  }
}