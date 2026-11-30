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

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsError, JsSuccess, Json}

class AddAttachmentResponseSpec
  extends AnyWordSpec
    with Matchers {

  "AddAttachmentResponse format" should {

    "write an AddAttachmentResponse to JSON" in {
      val response =
        AddAttachmentResponse(
          attachmentNumber     = 4,
          updateSequenceNumber = 2
        )

      Json.toJson(response) shouldBe
        Json.obj(
          "attachmentNumber"     -> 4,
          "updateSequenceNumber" -> 2
        )
    }

    "read an AddAttachmentResponse from JSON" in {
      val json =
        Json.obj(
          "attachmentNumber"     -> 4,
          "updateSequenceNumber" -> 2
        )

      json.validate[AddAttachmentResponse] shouldBe
        JsSuccess(
          AddAttachmentResponse(
            attachmentNumber     = 4,
            updateSequenceNumber = 2
          )
        )
    }

    "round trip an AddAttachmentResponse" in {
      val response =
        AddAttachmentResponse(
          attachmentNumber     = 7,
          updateSequenceNumber = 12
        )

      Json
        .toJson(response)
        .validate[AddAttachmentResponse] shouldBe
        JsSuccess(response)
    }

    "fail to read when attachmentNumber is missing" in {
      val json =
        Json.obj(
          "updateSequenceNumber" -> 2
        )

      json.validate[AddAttachmentResponse] shouldBe
        a[JsError]
    }

    "fail to read when updateSequenceNumber is missing" in {
      val json =
        Json.obj(
          "attachmentNumber" -> 4
        )

      json.validate[AddAttachmentResponse] shouldBe
        a[JsError]
    }

    "fail to read when attachmentNumber has the wrong type" in {
      val json =
        Json.obj(
          "attachmentNumber"     -> "four",
          "updateSequenceNumber" -> 2
        )

      json.validate[AddAttachmentResponse] shouldBe
        a[JsError]
    }

    "fail to read when updateSequenceNumber has the wrong type" in {
      val json =
        Json.obj(
          "attachmentNumber"     -> 4,
          "updateSequenceNumber" -> "two"
        )

      json.validate[AddAttachmentResponse] shouldBe
        a[JsError]
    }
  }
}