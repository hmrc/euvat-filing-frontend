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

package controllers

import controllers.actions.{DataRequiredAction, DataRetrievalAction, IdentifierAction}
import play.api.Logging
import play.api.i18n.{I18nSupport, Lang, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import queries.ClaimApplicationResponseQuery
import services.EuVatRefundsService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.SubmitClaimSuccessfulView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class SubmitClaimSuccessfulController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  val controllerComponents: MessagesControllerComponents,
  service: EuVatRefundsService,
  view: SubmitClaimSuccessfulView
)(using ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    request.userAnswers.get(ClaimApplicationResponseQuery) match {
      case Some(application) =>
        service
          .getSubmissionDateTime(application.applicationId)
          .map { response =>
            implicit val lang: Lang = messagesApi.preferred(request).lang
            Ok(view(application.applicationNumber, response.submissionDate))
          }
          .recover { case error =>
            logger.error(s"Unable to retrieve submission date and time for applicationId ${application.applicationId}", error)
            Redirect(routes.JourneyRecoveryController.onPageLoad())
          }
      case None =>
        logger.warn("Missing claim application for submission confirmation")
        Future.successful(Redirect(routes.JourneyRecoveryController.onPageLoad()))
    }
  }
}
