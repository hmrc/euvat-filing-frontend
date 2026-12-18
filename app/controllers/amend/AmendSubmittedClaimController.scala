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

import controllers.actions.*
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.amend.AmendSubmittedClaimView

import javax.inject.Inject

class AmendSubmittedClaimController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  val controllerComponents: MessagesControllerComponents,
  view: AmendSubmittedClaimView
) extends FrontendBaseController
    with I18nSupport {

  def onPageLoad(applicationId: Long): Action[AnyContent] =
    (identify andThen getData) { implicit request =>
      Ok(view(applicationId))
    }

  def onSubmit(applicationId: Long): Action[AnyContent] =
    (identify andThen getData) { implicit request =>
      // TODO DTR-10707 (F9.3): amend-application, cache new id, redirect to RA10.1
      Redirect(controllers.amend.routes.AmendSubmittedClaimController.onPageLoad(applicationId))
    }
}
