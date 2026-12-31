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

package controllers.warning

import controllers.actions.*
import controllers.claim.routes
import models.{AmendMode, CheckMode, Mode, NormalMode, RefundPeriod}
import pages.claim.RefundPeriodPage
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import queries.{JourneyAppIdQuery, JourneyVrnQuery}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.warning.RefundPeriodStartDateWarningView

import java.time.format.DateTimeFormatter
import java.time.{LocalDate, MonthDay, YearMonth}
import javax.inject.Inject

class RefundPeriodStartDateWarningController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  val controllerComponents: MessagesControllerComponents,
  view: RefundPeriodStartDateWarningView
) extends FrontendBaseController
    with I18nSupport {

  protected def today: LocalDate = LocalDate.now()

  private[controllers] def earliestPermittedStartDate(): YearMonth = {
    val cutoff = MonthDay.of(9, 30).atYear(today.getYear)
    if (!today.isAfter(cutoff)) {
      YearMonth.of(today.getYear - 1, 1)
    } else {
      YearMonth.of(today.getYear, 1)
    }
  }

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData) { implicit request =>
    request.userAnswers.get(RefundPeriodPage) match {
      case None => Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      case Some(refundPeriod) =>
        val startDate = refundPeriod.startDate.format(java.time.format.DateTimeFormatter.ofPattern("MM/yyyy"))
        val minDate = earliestPermittedStartDate().format(DateTimeFormatter.ofPattern("MM/yyyy"))
        val call = routes.RefundPeriodController.onPageLoad(mode)
        Ok(view(startDate, minDate, call, mode))
    }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData) { implicit request =>
    mode match {
      case NormalMode => Redirect(routes.ContactDetailsController.onPageLoad(NormalMode))
      case CheckMode  => Redirect(routes.CheckYourClaimDetailsController.onPageLoad())
      case AmendMode =>
        val vrn = request.userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Invalid or missing VRN"))
        val appId = request.userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Invalid or missing VRN"))
        Redirect(controllers.routes.IndexController.onPageLoad(vrn, appId)) // TODO RA10.1: default to the amend summary page once built
    }
  }
}
