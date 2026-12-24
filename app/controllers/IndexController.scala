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

import config.FrontendAppConfig
import controllers.actions.{DataRetrievalAction, IdentifierAction}
import models.UserAnswers
import play.api.i18n.I18nSupport
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import play.api.Logging
import queries.{JourneyAppIdQuery, JourneyVrnQuery}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class IndexController @Inject() (
  val controllerComponents: MessagesControllerComponents,
  identify: IdentifierAction,
  sessionRepository: SessionRepository,
  appConfig: FrontendAppConfig,
  getData: DataRetrievalAction
)(using ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(vrn: String, appId: Long): Action[AnyContent] = (identify andThen getData).async { implicit request =>
    val queryFlow = request.getQueryString("flow")
    val redirectCall = queryFlow match {
      case Some("view")   => controllers.view.routes.ClaimSummaryController.onPageLoad(appId)
      case Some("delete") => routes.DeleteClaimController.onPageLoad()
      case _              => routes.TaskListDashboardController.onPageLoad()
    }
    val userAnswers = request.userAnswers.getOrElse(UserAnswers(request.userId))

    val updatedAnswers = for {
      answersWithVrn   <- userAnswers.set(JourneyVrnQuery, vrn)
      answersWithAppId <- answersWithVrn.set(JourneyAppIdQuery, appId)
    } yield answersWithAppId

    Future.fromTry(updatedAnswers).flatMap { answers =>
      sessionRepository.set(answers).map(_ => Redirect(redirectCall))
    }

  }

  // Clear session before calling the manage frontend
  def redirectToManageClaim: Action[AnyContent] = (identify andThen getData).async { implicit request =>
    val clearSessionAnswer = request.userAnswers.getOrElse(UserAnswers(request.userId)).clear()
    sessionRepository.set(clearSessionAnswer).map(_ => Redirect(appConfig.claimDashboardUrl))
  }

}
