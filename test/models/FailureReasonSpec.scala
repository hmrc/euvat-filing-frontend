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
import play.api.libs.json.{
  JsError,
  JsNumber,
  JsString,
  JsSuccess,
  Json
}

class FailureReasonSpec
  extends AnyWordSpec
    with Matchers {

  "FailureReason format" should {

    "write Quarantine as QUARANTINE" in {
      Json.toJson[FailureReason](
        FailureReason.Quarantine
      ) shouldBe JsString("QUARANTINE")
    }

    "write Rejected as REJECTED" in {
      Json.toJson[FailureReason](
        FailureReason.Rejected
      ) shouldBe JsString("REJECTED")
    }

    "write Unknown as UNKNOWN" in {
      Json.toJson[FailureReason](
        FailureReason.Unknown
      ) shouldBe JsString("UNKNOWN")
    }

    "read QUARANTINE as Quarantine" in {
      JsString("QUARANTINE")
        .validate[FailureReason] shouldBe
        JsSuccess(FailureReason.Quarantine)
    }

    "read REJECTED as Rejected" in {
      JsString("REJECTED")
        .validate[FailureReason] shouldBe
        JsSuccess(FailureReason.Rejected)
    }

    "read UNKNOWN as Unknown" in {
      JsString("UNKNOWN")
        .validate[FailureReason] shouldBe
        JsSuccess(FailureReason.Unknown)
    }

    "round trip every supported failure reason" in {
      val reasons =
        Seq(
          FailureReason.Quarantine,
          FailureReason.Rejected,
          FailureReason.Unknown
        )

      reasons.foreach { reason =>
        Json
          .toJson[FailureReason](reason)
          .validate[FailureReason] shouldBe
          JsSuccess(reason)
      }
    }

    "fail to read an unsupported failure reason" in {
      val result =
        JsString("INVALID")
          .validate[FailureReason]

      result shouldBe a[JsError]

      result.asEither.left.toOption
        .get
        .flatMap(_._2)
        .map(_.message) should contain(
        "Unsupported Upscan failure reason: INVALID"
      )
    }

    "fail to read a lowercase failure reason" in {
      val result =
        JsString("rejected")
          .validate[FailureReason]

      result shouldBe a[JsError]
    }

    "fail to read a non-string JSON value" in {
      JsNumber(123)
        .validate[FailureReason] shouldBe
        a[JsError]
    }
  }
}