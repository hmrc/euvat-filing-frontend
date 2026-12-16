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
import models.requests.PurchaseImportListRequest
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.EuVatRefundsService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.{CurrencyConfig, CurrencyResolver}
import viewmodels.view.ViewPurchaseImportListSummary
import views.html.purchasesOrImports.PurchaseImportSummaryView

import javax.inject.Inject
import scala.concurrent.ExecutionContext

class ViewPurchasesImportsController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  val controllerComponents: MessagesControllerComponents,
  service: EuVatRefundsService,
  currencyConfig: CurrencyConfig,
  view: PurchaseImportSummaryView
)(using ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(applicationId: Long): Action[AnyContent] =
    (identify andThen getData).async { implicit request =>
      service
        .getPurchaseImportList(PurchaseImportListRequest(applicationId))
        .map { response =>
          val symbol = CurrencyResolver.symbolForTotal(response.purchaseImportList, currencyConfig.currencyConfig)
          val rows = ViewPurchaseImportListSummary.rows(response.purchaseImportList, currencyConfig.currencyConfig)
          Ok(
            view(
              form           = None,
              summaryList    = rows,
              totalItems     = response.totalItems,
              totalVatClaim  = response.totalVatClaims,
              currencySymbol = symbol,
              backLinkUrl    = Some(controllers.view.routes.ClaimSummaryController.onPageLoad(applicationId).url)
            )
          )
        }
        .recover { case e =>
          logger.error(s"F3.9 failed for applicationId $applicationId", e)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }
}
