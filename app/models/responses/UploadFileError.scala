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

enum UploadFileError(val messageKey: String) {
  case NoFileSelected extends UploadFileError("supportingDocuments.uploadFile.error.required")
  case EmptyFile      extends UploadFileError("supportingDocuments.uploadFile.error.empty")
  case FileTooLarge   extends UploadFileError("supportingDocuments.uploadFile.error.size")
  case UploadFailed   extends UploadFileError("supportingDocuments.uploadFile.error.uploadFailed")
  case Quarantine     extends UploadFileError("supportingDocuments.uploadFile.error.quarantine")
  case Rejected       extends UploadFileError("supportingDocuments.uploadFile.error.type")
}

object UploadFileError {

  def fromUpscanErrorCode(errorCode: String): UploadFileError = errorCode match {
    case "InvalidArgument" => NoFileSelected
    case "EntityTooSmall"  => EmptyFile
    case "EntityTooLarge"  => FileTooLarge
    case "Quarantine"      => Quarantine
    case "Rejected"        => Rejected
    case _                 => UploadFailed
  }
}
