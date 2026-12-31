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

package navigation

import controllers.claim.routes as claimRoutes
import models.{AmendMode, CheckMode, Mode, NormalMode, UserAnswers}
import pages.claim.{BusinessActivityPage, BusinessActivityTwoPage, CheckYourStateDetailsPage, CountryChangedPage}
import play.api.mvc.Call
import queries.{JourneyAppIdQuery, JourneyVrnQuery}
import utils.{ConfigLanguageMapping, CountryCode}

import javax.inject.{Inject, Singleton}
@Singleton
class ClaimNavigator @Inject() (configLanguageMapping: ConfigLanguageMapping) {

  def navigateFromRefundingCountryPage(mode: Mode, userAnswers: UserAnswers): Call = {
    CountryCode.findCountryCode(userAnswers) match {
      case Some(code) if configLanguageMapping.languagesFor(code).size <= 1 =>
        mode match {
          case NormalMode => claimRoutes.RefundPeriodController.onPageLoad(NormalMode)
          case CheckMode  => claimRoutes.CheckYourClaimDetailsController.onPageLoad()
          case AmendMode =>
            val vrn = userAnswers.get(JourneyVrnQuery).getOrElse(throw new IllegalAccessException("Invalid or missing VRN"))
            val appId = userAnswers.get(JourneyAppIdQuery).getOrElse(throw new IllegalStateException("Invalid or missing VRN"))
            controllers.routes.IndexController.onPageLoad(vrn, appId)
        } // TODO RA10.1: default to the amend summary page once built
      case _ => claimRoutes.RefundingLanguageController.onPageLoad(mode)
    }
  }

  def navigateFromRefundingLanguagePage(mode: Mode)(userAnswers: UserAnswers): Call = {
    mode match {
      case NormalMode => claimRoutes.RefundPeriodController.onPageLoad(NormalMode)
      case _ =>
        if (userAnswers.get(CountryChangedPage).contains(true)) {
          claimRoutes.RefundPeriodController.onPageLoad(CheckMode)
        } else {
          claimRoutes.CheckYourClaimDetailsController.onPageLoad()
        }
    }
  }

  def navigateFromBusinessActivityPage(mode: Mode)(userAnswers: UserAnswers): Call =
    userAnswers.get(BusinessActivityPage) match {
      case Some(true) => claimRoutes.BusinessActivityCodeTwoController.onPageLoad(mode)
      case _          => claimRoutes.CheckYourClaimDetailsController.onPageLoad()
    }

  def navigateFromBusinessActivity2Page(mode: Mode)(userAnswers: UserAnswers): Call =
    userAnswers.get(BusinessActivityTwoPage) match {
      case Some(true) => claimRoutes.BusinessActivityCodeThreeController.onPageLoad(mode)
      case _          => claimRoutes.CheckYourClaimDetailsController.onPageLoad()
    }

  def navigateFromCheckYourStateDetailsPage(mode: Mode)(userAnswers: UserAnswers): Call =
    userAnswers.get(CheckYourStateDetailsPage) match {
      case Some(_) => claimRoutes.CheckYourClaimDetailsController.onPageLoad()
      case _       => controllers.routes.JourneyRecoveryController.onPageLoad()
    }

}
