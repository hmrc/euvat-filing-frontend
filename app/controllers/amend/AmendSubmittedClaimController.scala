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

package controllers.amend

import config.FrontendAppConfig
import controllers.actions.*
import models.UserAnswers
import models.requests.AmendApplicationRequest
import models.responses.ApplicationResponse
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import queries.{ClaimApplicationResponseQuery, UpdateSequenceNumberQuery}
import repositories.SessionRepository
import services.EuVatRefundsService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.amend.AmendSubmittedClaimView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class AmendSubmittedClaimController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  service: EuVatRefundsService,
  sessionRepository: SessionRepository,
  config: FrontendAppConfig,
  val controllerComponents: MessagesControllerComponents,
  view: AmendSubmittedClaimView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(applicationId: Long): Action[AnyContent] =
    (identify andThen getData) { implicit request =>
      Ok(view(applicationId))
    }

  def onSubmit(applicationId: Long): Action[AnyContent] =
    (identify andThen getData).async { implicit request =>
      val userAnswers = request.userAnswers.getOrElse(UserAnswers(request.userId))

      (for {
        response <- service.getApplicationDetails(applicationId)
        original <- response.applicationDetails.headOption
                      .fold(Future.failed(new RuntimeException(s"No application details for applicationId: $applicationId")))(Future.successful)
        amended <- service.amendApplication(AmendApplicationRequest(applicationId, original.updateSeqNumber))
        updated <- Future.fromTry(
                     userAnswers
                       .set(
                         ClaimApplicationResponseQuery,
                         ApplicationResponse(
                           applicationId     = amended.newApplicationId,
                           applicationNumber = original.applicationNumber.getOrElse(""),
                           updateSeqNumber   = amended.newUpdateSequenceNum
                         )
                       )
                       .flatMap(_.set(UpdateSequenceNumberQuery, amended.newUpdateSequenceNum))
                   )
        _ <- sessionRepository.set(updated)
      } yield Redirect(config.claimDashboardUrl)) // TODO RA10.1: redirect to amend summary page
        .recover { case ex =>
          logger.error(s"Failed to create amendment for applicationId: $applicationId", ex)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }
}
