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

package controllers.view

import controllers.actions.{DataRetrievalAction, IdentifierAction}
import controllers.supportingdocuments.AttachmentDownload
import models.requests.GetAllAttachmentsRequest
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.{EuVatRefundsService, PaginationService}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.supportingdocuments.UploadedFilesView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ViewSupportingDocumentsController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  service: EuVatRefundsService,
  paginationService: PaginationService,
  val controllerComponents: MessagesControllerComponents,
  view: UploadedFilesView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging
    with AttachmentDownload {

  def onPageLoad(applicationId: Long, page: Int): Action[AnyContent] = (identify andThen getData).async { implicit request =>
    val baseUrl = routes.ViewSupportingDocumentsController.onPageLoad(applicationId).url
    if (page < 1) Future.successful(Redirect(baseUrl))
    else
      service
        .getAllAttachments(
          GetAllAttachmentsRequest(
            applicationId = applicationId,
            orderBy       = Some(0),
            sortOrder     = Some("ASC"),
            startAt       = Some(paginationService.startAt(page)),
            maxNumber     = Some(paginationService.recordsPerPage)
          )
        )
        .map { response =>
          val totalPages = paginationService.totalPages(response.totalAttachments)
          if (page > totalPages && totalPages > 0) Redirect(routes.ViewSupportingDocumentsController.onPageLoad(applicationId, totalPages))
          else
            Ok(
              view(
                attachments           = response.attachments,
                totalAttachments      = response.totalAttachments,
                paginationViewModel   = paginationService.paginate(response.totalAttachments, page, baseUrl),
                currentPage           = page,
                totalPages            = totalPages,
                firstRecord           = paginationService.startAt(page) + 1,
                maxFilesReached       = false,
                readOnlyApplicationId = Some(applicationId)
              )
            )
        }
        .recover { case e: Exception =>
          logger.error(s"Failed to retrieve attachments for applicationId: $applicationId", e)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
  }

  def onDownload(applicationId: Long, attachmentNumber: Int): Action[AnyContent] = (identify andThen getData).async { implicit request =>
    downloadAttachment(service, applicationId, attachmentNumber)
  }
}
