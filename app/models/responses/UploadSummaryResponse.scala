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

import play.api.libs.json.{Json, OFormat}

final case class UploadSummary(
  uploadId: String,
  reference: String,
  fileStatus: String,
  uploadUrl: Option[String],
  fields: Option[Map[String, String]]
)

object UploadSummary {
  val AwaitingUpload: String = "AWAITING_UPLOAD"

  implicit val format: OFormat[UploadSummary] = Json.format[UploadSummary]
}

final case class UploadSummaryResponse(applicationId: Long, uploads: Seq[UploadSummary])

object UploadSummaryResponse {
  implicit val format: OFormat[UploadSummaryResponse] = Json.format[UploadSummaryResponse]
}
