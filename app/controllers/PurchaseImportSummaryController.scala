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
import controllers.actions.*
import forms.PurchaseImportSummaryFormProvider
import models.{AmendMode, Mode, NormalMode, UserAnswers}
import models.requests.{DataRequest, PurchaseImportListRequest}
import navigation.Navigator
import pages.{PurchaseImportSummaryPage, PurchaseOrImportPage}
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Result}
import queries.{ClaimApplicationResponseQuery, PurchaseImportSummaryIncompleteQuery, PurchaseImportTotalItemsQuery}
import repositories.SessionRepository
import services.EuVatRefundsService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.CurrencyConfig
import viewmodels.checkAnswers.PurchaseImportListSummary
import views.html.purchasesOrImports.PurchaseImportSummaryView
import views.html.purchase.CheckYourPurchaseDetailsView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class PurchaseImportSummaryController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  val controllerComponents: MessagesControllerComponents,
  formProvider: PurchaseImportSummaryFormProvider,
  view: PurchaseImportSummaryView,
  currencyConfig: CurrencyConfig,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  service: EuVatRefundsService,
  viewDetails: CheckYourPurchaseDetailsView,
  appConfig: FrontendAppConfig
)(using ExecutionContext)
    extends FrontendBaseController
    with Logging
    with I18nSupport {

  val form: Form[Boolean] = formProvider()
  private var hasIncompleteRows: Boolean = false

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    mode match {
      case AmendMode => renderSummary(request.userAnswers, formToRender = None, badRequest = false, mode)
      case _ =>
        val preparedForm = request.userAnswers.get(PurchaseImportSummaryPage).fold(form)(form.fill)
        renderSummary(request.userAnswers, Some(preparedForm), badRequest = false, mode)
    }
  }

  def onSubmit: Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    val boundForm = form.bindFromRequest()
    boundForm.fold(
      formWithErrors => renderSummary(request.userAnswers, Some(formWithErrors), badRequest = true, NormalMode),
      value => saveAndRedirect(value)
    )
  }

  private def renderSummary(
    userAnswers: UserAnswers,
    formToRender: Option[Form[Boolean]],
    badRequest: Boolean,
    mode: Mode
  )(implicit request: DataRequest[AnyContent]): Future[Result] = {
    getApplicationId(userAnswers).fold(recoveryPage("Missing or invalid applicationId")) { applicationId =>
      service
        .getPurchaseImportList(PurchaseImportListRequest(applicationId))
        .flatMap { summaryResponse =>
          Future.fromTry(userAnswers.set(PurchaseImportTotalItemsQuery, summaryResponse.totalItems)).flatMap { updatedAnswers =>
            sessionRepository.set(updatedAnswers).map { _ =>
              val summaryListRows =
                PurchaseImportListSummary.rows(updatedAnswers, summaryResponse.purchaseImportList, currencyConfig.currencyConfig, mode)
              hasIncompleteRows = summaryListRows.exists(row => row.value.content.asHtml.body.contains("Incomplete"))
              val continueUrl = Option.when(mode == AmendMode)(appConfig.claimDashboardUrl) // TODO RA10.1: amend summary page
              val page = view(formToRender, summaryListRows, summaryResponse.totalItems, summaryResponse.totalVatClaims, continueUrl = continueUrl)
              if (badRequest) BadRequest(page) else Ok(page)
            }
          }
        }
        .recover { case ex =>
          logger.error(s"Failed to load purchases and imports for applicationId: $applicationId", ex)
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
        }
    }
  }

  private def saveAndRedirect(value: Boolean)(implicit request: DataRequest[AnyContent]): Future[Result] = {
    for {
      userAnswers        <- Future.fromTry(request.userAnswers.set(PurchaseImportSummaryIncompleteQuery, hasIncompleteRows))
      answersWithSummary <- Future.fromTry(userAnswers.set(PurchaseImportSummaryPage, value))
      updatedAnswers     <- Future.fromTry(answersWithSummary.remove(PurchaseOrImportPage))
      _                  <- sessionRepository.set(updatedAnswers)
      result <-
        if (value) {
          Future.successful(Redirect(routes.PurchaseOrImportController.onPageLoad))
        } else {
          Future.successful(Redirect(routes.TaskListDashboardController.onPageLoad()))
        }
    } yield result
  }

  private def recoveryPage(msg: String): Future[Result] = {
    logger.warn(msg)
    Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
  }

  private def getApplicationId(userAnswers: UserAnswers): Option[Long] =
    userAnswers.get(ClaimApplicationResponseQuery).map(_.applicationId)

}
