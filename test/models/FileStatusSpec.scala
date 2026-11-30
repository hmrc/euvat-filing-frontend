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
import play.api.libs.json.*

class FileStatusSpec
  extends AnyWordSpec
    with Matchers {

  "FileStatus format" should {

    "write AwaitingUpload as AWAITING_UPLOAD" in {
      Json.toJson[FileStatus](
        FileStatus.AwaitingUpload
      ) shouldBe JsString("AWAITING_UPLOAD")
    }

    "write Ready as READY" in {
      Json.toJson[FileStatus](
        FileStatus.Ready
      ) shouldBe JsString("READY")
    }

    "write Failed as FAILED" in {
      Json.toJson[FileStatus](
        FileStatus.Failed
      ) shouldBe JsString("FAILED")
    }

    "read AWAITING_UPLOAD as AwaitingUpload" in {
      JsString("AWAITING_UPLOAD")
        .validate[FileStatus] shouldBe
        JsSuccess(FileStatus.AwaitingUpload)
    }

    "read READY as Ready" in {
      JsString("READY")
        .validate[FileStatus] shouldBe
        JsSuccess(FileStatus.Ready)
    }

    "read FAILED as Failed" in {
      JsString("FAILED")
        .validate[FileStatus] shouldBe
        JsSuccess(FileStatus.Failed)
    }

    "round trip every supported file status" in {
      FileStatus.values.foreach { status =>
        Json
          .toJson[FileStatus](status)
          .validate[FileStatus] shouldBe
          JsSuccess(status)
      }
    }

    "fail to read an unknown file status" in {
      val result =
        JsString("UNKNOWN")
          .validate[FileStatus]

      result shouldBe
        JsError("Unknown file status: UNKNOWN")
    }

    "fail to read a lowercase file status" in {
      val result =
        JsString("ready")
          .validate[FileStatus]

      result shouldBe
        JsError("Unknown file status: ready")
    }

    "fail to read a numeric file status" in {
      val result =
        JsNumber(123)
          .validate[FileStatus]

      result shouldBe
        JsError("File status must be a string")
    }

    "fail to read a boolean file status" in {
      val result =
        JsBoolean(true)
          .validate[FileStatus]

      result shouldBe
        JsError("File status must be a string")
    }

    "fail to read a null file status" in {
      val result =
        JsNull
          .validate[FileStatus]

      result shouldBe
        JsError("File status must be a string")
    }
  }

  "FileStatus" should {

    "expose the expected jsonValue for each status" in {
      FileStatus.AwaitingUpload.jsonValue shouldBe
        "AWAITING_UPLOAD"

      FileStatus.Ready.jsonValue shouldBe
        "READY"

      FileStatus.Failed.jsonValue shouldBe
        "FAILED"
    }
  }
}