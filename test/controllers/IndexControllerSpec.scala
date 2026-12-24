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

import base.SpecBase
import config.FrontendAppConfig
import models.UserAnswers
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import pages.QuestionPage
import play.api.inject.bind
import play.api.libs.json.{JsPath, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository

import scala.concurrent.Future

class IndexControllerSpec extends SpecBase {
  private val vrn = "500000880"
  private val appId = 777L

  "Index Controller" - {
    "Calling onPageLoad method" - {
      "must redirect to the task list dashboard and display the correct view for new claim" in {
        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.onPageLoad(vrn, appId).url + "?flow=new")
          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustBe routes.TaskListDashboardController.onPageLoad().url
        }
      }

      "must redirect to the task list dashboard and display the correct view for view claim" in {
        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.onPageLoad(vrn, appId).url + "?flow=view")
          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustBe controllers.view.routes.ClaimSummaryController.onPageLoad(appId).url
        }
      }

      "must redirect to the task list dashboard and display the correct view for delete claim" in {
        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.onPageLoad(vrn, appId).url + "?flow=delete")
          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustBe routes.DeleteClaimController.onPageLoad().url
        }
      }

      "must redirect to the task list dashboard and display the correct view for amend claim" in {
        val application = applicationBuilder(userAnswers = None).build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.onPageLoad(vrn, appId).url + "?flow=amend")
          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustBe routes.TaskListDashboardController.onPageLoad().url
        }
      }
    }

    "Calling redirectToManageClaim method" - {
      case object DummyPage extends QuestionPage[String] {
        override def path: JsPath = JsPath \ "dummy"
      }

      "redirectToManageClaim must clear session data and redirect" in {
        val mockSessionRepository = mock[SessionRepository]
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

        val populatedAnswers = emptyUserAnswers.set(DummyPage, "value").success.value

        val application =
          applicationBuilder(userAnswers = Some(populatedAnswers))
            .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
            .build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.redirectToManageClaim().url)
          val result = route(application, request).value

          val config = application.injector.instanceOf[FrontendAppConfig]

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual config.claimDashboardUrl

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
          verify(mockSessionRepository).set(captor.capture())
          captor.getValue.data mustBe Json.obj()
        }
      }

      "redirectToManageClaim must still redirect even if sessionRepository.set returns true" in {
        val mockSessionRepository = mock[SessionRepository]
        when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

        val application =
          applicationBuilder(userAnswers = None)
            .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
            .build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.redirectToManageClaim().url)
          val result = route(application, request).value

          val config = application.injector.instanceOf[FrontendAppConfig]

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual config.claimDashboardUrl
        }
      }

      "redirectToManageClaim must still redirect even if sessionRepository.set returns false" in {
        val mockSessionRepository = mock[SessionRepository]
        when(mockSessionRepository.set(any())) thenReturn Future.successful(false)

        val application =
          applicationBuilder(userAnswers = Some(emptyUserAnswers))
            .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
            .build()

        running(application) {
          val request = FakeRequest(GET, routes.IndexController.redirectToManageClaim().url)
          val result = route(application, request).value

          val config = application.injector.instanceOf[FrontendAppConfig]

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual config.claimDashboardUrl
        }
      }

    }

  }
}
