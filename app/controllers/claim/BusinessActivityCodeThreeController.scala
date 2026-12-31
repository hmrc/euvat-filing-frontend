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

package controllers.claim

import controllers.actions.*
import forms.claim.BusinessActivityCodeThreeFormProvider
import models.{AmendMode, CheckMode, Mode, NormalMode, UserAnswers}
import navigation.Navigator
import pages.*
import pages.claim.{BusinessActivityCodePage, BusinessActivityCodeThreePage, BusinessActivityCodeTwoPage}
import play.api.Logger
import play.api.data.FormError
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import queries.{ClaimDetailsAmendedQuery, ClaimDetailsCompletedQuery, JourneyAppIdQuery, JourneyVrnQuery}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.ControllerHelpers.*
import views.html.claim.BusinessActivityCodeThreeView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

class BusinessActivityCodeThreeController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  formProvider: BusinessActivityCodeThreeFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: BusinessActivityCodeThreeView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData) { implicit request =>
    val form = formProvider()
    val preparedForm = request.userAnswers.get(BusinessActivityCodeThreePage).fold(form)(form.fill)
    Ok(view(preparedForm, mode))
  }

  def onSubmit(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData).async { implicit request =>
    val baseAnswers: UserAnswers = request.userAnswers
    val excludeCodes = baseAnswers.get(BusinessActivityCodePage).toSeq.toSet ++ baseAnswers.get(BusinessActivityCodeTwoPage).toSeq.toSet
    val form = formProvider()

    val boundResult = form
      .bindFromRequest()
      .fold(
        formWithErrors => {
          val typed = request.body.asFormUrlEncoded.flatMap(_.get("valueTyped").flatMap(_.headOption)).getOrElse("")
          val submitted = request.body.asFormUrlEncoded.flatMap(_.get("value").flatMap(_.headOption)).getOrElse("")
          val duplicateFrom =
            if (baseAnswers.get(BusinessActivityCodeTwoPage).contains(submitted)) Some("Business activity 2")
            else if (baseAnswers.get(BusinessActivityCodePage).contains(submitted)) Some("Business activity 1")
            else None

          if (duplicateFrom.isDefined) {
            val duplicateError = FormError("value", "businessActivityCodeThree.error.duplicate", Seq(duplicateFrom.get, submitted))
            val filtered = formWithErrors.errors.filterNot(e => e.key == "value")
            val adjustedForm = formWithErrors.copy(errors = filtered :+ duplicateError)
            Future.successful(BadRequest(view(adjustedForm, mode)))
          } else {
            val adjustedForm = if (typed.trim.nonEmpty) {
              val filtered = formWithErrors.errors.filterNot(e => e.key == "value" && e.message == "businessActivityCodeThree.error.required")
              formWithErrors.copy(errors = filtered :+ FormError("value", "businessActivityCodeThree.error.invalid"))
            } else {
              formWithErrors
            }
            Future.successful(BadRequest(view(adjustedForm, mode)))
          }
        },
        value => {
          val duplicateFrom =
            if (baseAnswers.get(BusinessActivityCodeTwoPage).contains(value)) Some("Business activity 2")
            else if (baseAnswers.get(BusinessActivityCodePage).contains(value)) Some("Business activity 1")
            else None

          duplicateFrom match {
            case Some(from) =>
              val duplicateError = FormError("value", "businessActivityCodeThree.error.duplicate")
              val duplicateForm = form.fill(value).withError(duplicateError)
              Future.successful(BadRequest(view(duplicateForm, mode)))
            case None =>
              val isChanged = baseAnswers.get(BusinessActivityCodeThreePage) match {
                case Some(existing) => existing != value
                case None           => true
              }
              for {
                updatedAnswers <- Future.fromTry(baseAnswers.set(BusinessActivityCodeThreePage, value))
                updatedAnswers2 <- if (isChanged && updatedAnswers.get(ClaimDetailsCompletedQuery).contains(true))
                                     Future.fromTry(updatedAnswers.set(ClaimDetailsAmendedQuery, true))
                                   else
                                     Future.successful(updatedAnswers)
                _ <- sessionRepository.set(updatedAnswers2)
              } yield mode match {
                case CheckMode  => Redirect(routes.BusinessActivityThreeController.onPageLoad())
                case NormalMode => Redirect(navigator.nextPage(BusinessActivityCodeThreePage, mode, updatedAnswers2))
                case AmendMode =>
                  val vrn = updatedAnswers2.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Invalid or missing VRN"))
                  val appId = updatedAnswers2.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Invalid or missing VRN"))
                  Redirect(controllers.routes.IndexController.onPageLoad(vrn, appId)) // TODO RA10.1: default to the amend summary page once built
              }
          }
        }
      )

    boundResult.recover { case NonFatal(e) =>
      Logger(getClass).error("Error in BusinessActivityCodeThreeController.onSubmit", e)
      BadRequest(view(form.bindFromRequest(), mode))
    }
  }
}
