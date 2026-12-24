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
import controllers.actions.{DataRequiredAction, DataRetrievalAction, IdentifierAction}
import play.api.i18n.Lang
import play.api.mvc.*
import queries.{JourneyAppIdQuery, JourneyVrnQuery}
import uk.gov.hmrc.play.language.{LanguageController, LanguageUtils}

import javax.inject.Inject

class LanguageSwitchController @Inject() (
  appConfig: FrontendAppConfig,
  languageUtils: LanguageUtils,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  cc: ControllerComponents
) extends LanguageController(languageUtils, cc) {
  override def fallbackURL: String = routes.JourneyRecoveryController.onPageLoad().url

  override def languageMap: Map[String, Lang] = appConfig.languageMap

  private val SwitchIndicatorKey = "switching-language"
  private val FlashWithSwitchIndicator = Flash(Map(SwitchIndicatorKey -> "true"))
  override def switchToLanguage(language: String): Action[AnyContent] = (identify andThen getData andThen requireData) { implicit request =>
    val enabled: Boolean = languageMap.get(language).exists(languageUtils.isLangAvailable)
    val lang: Lang =
      if (enabled) languageMap.getOrElse(language, languageUtils.getCurrentLang)
      else languageUtils.getCurrentLang

    val vrn: String = request.userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Missing or invalid Vrn"))
    val appId: Long = request.userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Missing or invalid appId"))

    val redirectURL: String = routes.IndexController.onPageLoad(vrn, appId).url

    Redirect(redirectURL).withLang(Lang.apply(lang.code)).flashing(FlashWithSwitchIndicator)
  }

}
