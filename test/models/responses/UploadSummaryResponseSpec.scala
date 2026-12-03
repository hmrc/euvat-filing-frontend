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
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.libs.json.Json

class UploadSummaryResponseSpec extends AnyFreeSpec with Matchers {

  private val awaitingUpload = UploadSummary(
    uploadId   = "upload-1",
    reference  = "ref-123",
    fileStatus = FileStatus.AwaitingUpload,
    fileName   = Some("test1.jpg"),
    uploadUrl  = Some("https://upscan.example/upload"),
    fields     = Some(Map("key" -> "ref-123", "acl" -> "private"))
  )

  "UploadSummaryResponse" - {

    "must read the upload summary sent by the backend" in {
      val backendJson = Json.parse(
        s"""{
          |  "applicationId": 133,
          |  "uploads": [
          |    {
          |      "uploadId": "upload-1",
          |      "reference": "ref-123",
          |      "fileName": "test1.jpg",
          |      "fileStatus": "AWAITING_UPLOAD",
          |      "uploadUrl": "https://upscan.example/upload",
          |      "fields": { "key": "ref-123", "acl": "private" }
          |    }
          |  ]
          |}""".stripMargin
      )

      backendJson.as[UploadSummaryResponse] mustEqual UploadSummaryResponse(133L, Seq(awaitingUpload))
    }

    "must read an upload without an upload url or fields" in {
      val backendJson = Json.parse(
        s"""{
          |  "applicationId": 133,
          |  "uploads": [
          |    { "uploadId": "upload-2", "reference": "ref-456", "fileStatus": "READY" }
          |  ]
          |}""".stripMargin
      )

      backendJson.as[UploadSummaryResponse].uploads mustEqual Seq(
        UploadSummary("upload-2", "ref-456", FileStatus.Ready, fileName = None, uploadUrl = None, fields = None)
      )
    }

    "must write and read back the same summary, so it can be stored in the session" in {
      val summary = UploadSummaryResponse(133L, Seq(awaitingUpload))

      Json.toJson(summary).as[UploadSummaryResponse] mustEqual summary
    }
  }
}
