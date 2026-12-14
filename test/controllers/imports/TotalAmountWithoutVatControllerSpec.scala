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

package controllers.imports

import base.SpecBase
import forms.imports.TotalAmountWithoutVatFormProvider
import models.{CheckMode, Mode, NormalMode, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{times, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.claim.RefundingCountryPage
import pages.imports.{ImportTotalVatClaimPage, TotalAmountWithoutVatPage, TotalVatPaidImportPage}
import pages.purchase.RefundingCurrencyPage
import play.api.Application
import play.api.data.Form
import play.api.i18n.MessagesApi
import play.api.inject.bind
import play.api.mvc.Request
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.purchasesOrImports.PurchaseOrImportTotalAmountWithoutVatView

import scala.concurrent.Future

class TotalAmountWithoutVatControllerSpec extends SpecBase with MockitoSugar {

  val formProvider = new TotalAmountWithoutVatFormProvider()
  val form: Form[BigDecimal] = formProvider()
  lazy val totalAmountWithoutVatRoute: String = routes.TotalAmountWithoutVatController.onPageLoad(NormalMode).url

  private def expectedView(
    application: Application,
    request: Request[?],
    boundForm: Form[?],
    mode: Mode = NormalMode,
    currencySymbol: String = "€",
    currencyName: String = "Euro"
  ): String = {
    val view = application.injector.instanceOf[PurchaseOrImportTotalAmountWithoutVatView]
    view(
      boundForm,
      routes.TotalAmountWithoutVatController.onSubmit(mode),
      "import.totalAmountWithoutVat",
      "import.caption",
      currencySymbol,
      currencyName
    )(request, messages(application)).toString
  }

  "TotalAmountWithoutVat Controller" - {

    "must return OK and the correct view for a GET" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, totalAmountWithoutVatRoute)
        val result = route(application, request).value

        status(result) mustEqual OK
        normalizeHtml(contentAsString(result)) mustEqual normalizeHtml(expectedView(application, request, form))
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {
      val userAnswers = UserAnswers(userAnswersId).set(TotalAmountWithoutVatPage, BigDecimal("12.34")).success.value
      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, totalAmountWithoutVatRoute)
        val result = route(application, request).value

        status(result) mustEqual OK
        normalizeHtml(contentAsString(result)) mustEqual normalizeHtml(
          expectedView(application, request, form.fill(BigDecimal("12.34")))
        )
      }
    }

    "must show selected currency symbol for a multi-currency country" in {
      val userAnswers = UserAnswers(userAnswersId)
        .set(RefundingCountryPage, "BG")
        .success
        .value
        .set(RefundingCurrencyPage, "BGN")
        .success
        .value
      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, totalAmountWithoutVatRoute)
        val result = route(application, request).value

        status(result) mustEqual OK
        normalizeHtml(contentAsString(result)) mustEqual normalizeHtml(
          expectedView(application, request, form, currencySymbol = "лв", currencyName = "Bulgarian Lev (лв)")
        )
      }
    }

    "must show the Welsh currency name when the page is in Welsh" in {
      val userAnswers = UserAnswers(userAnswersId)
        .set(RefundingCountryPage, "BG")
        .success
        .value
        .set(RefundingCurrencyPage, "BGN")
        .success
        .value
      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, totalAmountWithoutVatRoute)
          .withHeaders("Accept-language" -> "cy")
        val result = route(application, request).value
        val messagesApi = application.injector.instanceOf[MessagesApi]
        val welshName = messagesApi.preferred(request)("refundingCurrency.bulgarianLev", "лв")

        status(result) mustEqual OK
        contentAsString(result) must include(welshName.toLowerCase)
      }
    }

    "must redirect to the total VAT paid page when valid data is submitted" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.TotalAmountWithoutVatController.onSubmit(NormalMode).url)
          .withFormUrlEncodedBody(("value", "123.45"))
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.TotalVatPaidImportController.onPageLoad(NormalMode).url
        verify(mockSessionRepository).set(any())
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {
      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(POST, routes.TotalAmountWithoutVatController.onSubmit(NormalMode).url)
          .withFormUrlEncodedBody(("value", ""))

        val boundForm = form.bind(Map("value" -> ""))
        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        normalizeHtml(contentAsString(result)) mustEqual normalizeHtml(expectedView(application, request, boundForm))
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {
      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, totalAmountWithoutVatRoute)
        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {
      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(POST, routes.TotalAmountWithoutVatController.onSubmit(NormalMode).url)
          .withFormUrlEncodedBody(("value", "123.45"))
        val result = route(application, request).value
        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must go back to check your answers and keep the VAT answers when the amount is unchanged in CheckMode" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val userAnswers = emptyUserAnswers
        .set(TotalAmountWithoutVatPage, BigDecimal("123.45"))
        .success
        .value
        .set(TotalVatPaidImportPage, BigDecimal(20))
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.TotalAmountWithoutVatController.onSubmit(CheckMode).url)
          .withFormUrlEncodedBody(("value", "123.45"))
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.CheckYourImportDetailsController.onPageLoad().url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository, times(1)).set(captor.capture())
        captor.getValue.get(TotalVatPaidImportPage) mustBe Some(BigDecimal(20))
      }
    }

    "must clear the VAT answers and ask for the VAT paid again when the amount changes in CheckMode" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      val userAnswers = emptyUserAnswers
        .set(TotalAmountWithoutVatPage, BigDecimal(100))
        .success
        .value
        .set(TotalVatPaidImportPage, BigDecimal(20))
        .success
        .value
        .set(ImportTotalVatClaimPage, BigDecimal(10))
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(bind[SessionRepository].toInstance(mockSessionRepository))
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.TotalAmountWithoutVatController.onSubmit(CheckMode).url)
          .withFormUrlEncodedBody(("value", "123.45"))
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.TotalVatPaidImportController.onPageLoad(CheckMode).url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository, times(1)).set(captor.capture())
        captor.getValue.get(TotalAmountWithoutVatPage) mustBe Some(BigDecimal("123.45"))
        captor.getValue.get(TotalVatPaidImportPage) mustBe None
        captor.getValue.get(ImportTotalVatClaimPage) mustBe None
      }
    }
  }
}
