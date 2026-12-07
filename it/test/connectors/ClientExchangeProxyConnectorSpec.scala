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

package connectors

import models.ClientListWaitTimes
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.libs.json.Json
import uk.gov.hmrc.http.client.{HttpClientV2, RequestBuilder}
import uk.gov.hmrc.http.{HeaderCarrier, HttpResponse, StringContextOps, UpstreamErrorResponse}
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import java.net.URL
import scala.concurrent.{ExecutionContext, Future}

class ClientExchangeProxyConnectorSpec extends AnyWordSpec with Matchers with MockitoSugar with ScalaFutures {
  implicit val ec: ExecutionContext = ExecutionContext.global
  implicit val hc: HeaderCarrier = HeaderCarrier()

  private val response = """<gwe:AsynchronousProcessWaitTime xmlns:gwe="gwe" browserInterval="8000">
                           |  <BusinessServiceInterval>1000</BusinessServiceInterval>
                           |  <BusinessServiceInterval>2000</BusinessServiceInterval>
                           |</gwe:AsynchronousProcessWaitTime>""".stripMargin

  "ClientExchangeProxyConnector" should {
    "request an EUVAT client list and preserve the returned interval order" in {
      val config = mock[ServicesConfig]
      val http = mock[HttpClientV2]
      val builder = mock[RequestBuilder]
      when(config.baseUrl("client-exchange-proxy")).thenReturn("https://proxy.example")
      when(http.get(any())(any())).thenReturn(builder)
      when(builder.execute[HttpResponse](any(), any())).thenReturn(Future.successful(HttpResponse(200, response)))

      val connector = new ClientExchangeProxyConnector(config, http)
      connector.initiateClientListDownload("credential", "agent").futureValue shouldBe ClientListWaitTimes(8000, List(1000, 2000))
      verify(http).get(url"https://proxy.example/client-exchange-proxy/EUVAT/credential/agent/clientlist")
    }

    "propagate an unsuccessful proxy response with 503 status" in {
      val config = mock[ServicesConfig]
      val http = mock[HttpClientV2]
      val builder = mock[RequestBuilder]
      when(config.baseUrl("client-exchange-proxy")).thenReturn("https://proxy.example")
      when(http.get(any())(any())).thenReturn(builder)
      when(builder.execute[HttpResponse](any(), any())).thenReturn(Future.successful(HttpResponse(503, "")))

      val error = new ClientExchangeProxyConnector(config, http).initiateClientListDownload("credential", "agent").failed.futureValue
      error shouldBe a[UpstreamErrorResponse]
      error match {
        case upstream: UpstreamErrorResponse => upstream.statusCode shouldBe 503
        case other                           => fail(s"Unexpected error: $other")
      }
    }

    "keep identifiers within their URL path segments" in {
      val config = mock[ServicesConfig]
      val http = mock[HttpClientV2]
      val builder = mock[RequestBuilder]
      when(config.baseUrl("client-exchange-proxy")).thenReturn("https://proxy.example")
      when(http.get(any())(any())).thenReturn(builder)
      when(builder.execute[HttpResponse](any(), any())).thenReturn(Future.successful(HttpResponse(200, "")))

      new ClientExchangeProxyConnector(config, http).initiateClientListDownload("credential/other", "agent?query=value").futureValue
      val captured = ArgumentCaptor.forClass(classOf[URL])
      verify(http).get(captured.capture())(any())
      captured.getValue.getPath shouldBe "/client-exchange-proxy/EUVAT/credential%2Fother/agent%3Fquery=value/clientlist"
      captured.getValue.getQuery shouldBe null
    }

    "propagate transport failures" in {
      val config = mock[ServicesConfig]
      val http = mock[HttpClientV2]
      val builder = mock[RequestBuilder]
      val failure = new RuntimeException("connection failed")
      when(config.baseUrl("client-exchange-proxy")).thenReturn("https://proxy.example")
      when(http.get(any())(any())).thenReturn(builder)
      when(builder.execute[HttpResponse](any(), any())).thenReturn(Future.failed(failure))

      new ClientExchangeProxyConnector(config, http).initiateClientListDownload("credential", "agent").failed.futureValue shouldBe failure
    }
  }

  "Client-list wait-time parsing" should {
    "support preserving the intervals as JSON without changing their order" in {
      val times = ClientListWaitTimes(8000, List(2000, 1000, 5000))
      Json.fromJson[ClientListWaitTimes](Json.toJson(times)).get shouldBe times
    }

    "use defaults when no wait times are returned" in {
      ClientExchangeProxyConnector.parseWaitTimes("") shouldBe ClientListWaitTimes.defaults
      ClientExchangeProxyConnector.parseWaitTimes("<AsynchronousProcessWaitTime/>") shouldBe ClientListWaitTimes.defaults
    }

    "default only the missing intervals" in {
      ClientExchangeProxyConnector.parseWaitTimes("<AsynchronousProcessWaitTime browserInterval=\"8000\"/>") shouldBe
        ClientListWaitTimes(8000, List(1000, 5000))
      ClientExchangeProxyConnector.parseWaitTimes(
        "<AsynchronousProcessWaitTime><BusinessServiceInterval>2000</BusinessServiceInterval></AsynchronousProcessWaitTime>"
      ) shouldBe ClientListWaitTimes(1000, List(2000))
    }

    "reject invalid intervals, unexpected XML and external entities" in {
      intercept[NumberFormatException] {
        ClientExchangeProxyConnector.parseWaitTimes("<AsynchronousProcessWaitTime browserInterval=\"invalid\"/>")
      }
      intercept[IllegalArgumentException] {
        ClientExchangeProxyConnector.parseWaitTimes("<AsynchronousProcessWaitTime browserInterval=\"0\"/>")
      }
      intercept[IllegalArgumentException] {
        ClientExchangeProxyConnector.parseWaitTimes("<Unexpected/>")
      }
      intercept[Exception] {
        ClientExchangeProxyConnector.parseWaitTimes(
          """<!DOCTYPE x [<!ENTITY ext SYSTEM "file:///etc/passwd">]><AsynchronousProcessWaitTime browserInterval="&ext;"/>"""
        )
      }
    }
  }
}
