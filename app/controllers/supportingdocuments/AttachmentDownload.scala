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

package controllers.supportingdocuments

import play.api.Logging
import play.api.mvc.{Request, Result}
import services.EuVatRefundsService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.AttachmentMimeType

import java.util.Base64
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try

trait AttachmentDownload { self: FrontendBaseController & Logging =>

  protected def downloadAttachment(service: EuVatRefundsService, applicationId: Long, attachmentNumber: Int)(implicit
    request: Request[?],
    ec: ExecutionContext
  ): Future[Result] =
    service
      .getFullAttachmentDetails(applicationId, attachmentNumber)
      .map { response =>
        response.fileContent.flatMap(content => Try(Base64.getDecoder.decode(content)).toOption) match {
          case Some(bytes) =>
            val fileName = response.fileName.getOrElse(s"attachment-$attachmentNumber").replace("\"", "")
            Ok(bytes)
              .as(AttachmentMimeType.forFileType(response.fileType))
              .withHeaders(CONTENT_DISPOSITION -> s"""attachment; filename="$fileName"""")
          case None =>
            logger.warn(s"No valid file content for applicationId: $applicationId, attachmentNumber: $attachmentNumber")
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
      }
      .recover { case e: Exception =>
        logger.error(s"Failed to retrieve full attachment for applicationId: $applicationId, attachmentNumber: $attachmentNumber", e)
        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
}
