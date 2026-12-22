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

import config.{FrontendAppConfig, InternationalCurrencyProvider}
import controllers.actions.{DataRetrievalAction, IdentifierAction}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.EuVatRefundsService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.view.ClaimSummaryViewModel
import views.html.ClaimSummaryView

import javax.inject.Inject
import scala.concurrent.ExecutionContext

class ClaimSummaryController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  val controllerComponents: MessagesControllerComponents,
  view: ClaimSummaryView,
  service: EuVatRefundsService,
  currencyProvider: InternationalCurrencyProvider,
  config: FrontendAppConfig
)(using ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(appId: Long): Action[AnyContent] = (identify andThen getData).async { implicit request =>
    println(s"************* applicationId: $appId")
    service
      .getApplicationDetails(appId)
      .map { response =>
        response.applicationDetails.headOption match {
          case Some(details) =>
            Ok(view(ClaimSummaryViewModel(details, currencyProvider.currencies, config)))
          case None =>
            logger.error(s"No application details found for applicationId: $appId")
            Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
      }
      .recover { case ex =>
        logger.error(s"Error while retrieving application details for appId: $appId", ex)
        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
  }
}
