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
import play.api.libs.json.{JsError, JsSuccess, Json}

class FailureDetailsSpec
  extends AnyWordSpec
    with Matchers {

  "FailureDetails format" should {

    "write FailureDetails to JSON" in {
      val failureDetails =
        FailureDetails(
          failureReason = FailureReason.Rejected,
          message       = "MIME type is not allowed"
        )

      Json.toJson(failureDetails) shouldBe
        Json.obj(
          "failureReason" -> "REJECTED",
          "message"       -> "MIME type is not allowed"
        )
    }

    "read FailureDetails from JSON" in {
      val json =
        Json.obj(
          "failureReason" -> "REJECTED",
          "message"       -> "MIME type is not allowed"
        )

      json.validate[FailureDetails] shouldBe
        JsSuccess(
          FailureDetails(
            failureReason = FailureReason.Rejected,
            message       = "MIME type is not allowed"
          )
        )
    }

    "round trip FailureDetails" in {
      val failureDetails =
        FailureDetails(
          failureReason = FailureReason.Rejected,
          message       = "Upload rejected"
        )

      Json
        .toJson(failureDetails)
        .validate[FailureDetails] shouldBe
        JsSuccess(failureDetails)
    }

    "fail to read when failureReason is missing" in {
      val json =
        Json.obj(
          "message" -> "Upload rejected"
        )

      json.validate[FailureDetails] shouldBe
        a[JsError]
    }

    "fail to read when message is missing" in {
      val json =
        Json.obj(
          "failureReason" -> "REJECTED"
        )

      json.validate[FailureDetails] shouldBe
        a[JsError]
    }

    "fail to read when failureReason is invalid" in {
      val json =
        Json.obj(
          "failureReason" -> "UNKNOWN_FAILURE_REASON",
          "message"       -> "Upload rejected"
        )

      json.validate[FailureDetails] shouldBe
        a[JsError]
    }

    "fail to read when message has an invalid type" in {
      val json =
        Json.obj(
          "failureReason" -> "REJECTED",
          "message"       -> 123
        )

      json.validate[FailureDetails] shouldBe
        a[JsError]
    }
  }
}