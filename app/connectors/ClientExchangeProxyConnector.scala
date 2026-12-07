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
import org.w3c.dom.{Element, Node}
import org.xml.sax.InputSource
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, HttpReadsInstances, HttpResponse, StringContextOps, UpstreamErrorResponse}
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import java.io.StringReader
import javax.inject.{Inject, Singleton}
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class ClientExchangeProxyConnector @Inject() (config: ServicesConfig, http: HttpClientV2)(implicit ec: ExecutionContext)
    extends HttpReadsInstances {

  private val baseUrl = config.baseUrl("client-exchange-proxy") + "/client-exchange-proxy"

  def initiateClientListDownload(credentialId: String, agentId: String)(implicit hc: HeaderCarrier): Future[ClientListWaitTimes] =
    http
      .get(url"$baseUrl/EUVAT/$credentialId/$agentId/clientlist")
      .execute[HttpResponse]
      .map { response =>
        if (response.status < 200 || response.status >= 300) {
          throw UpstreamErrorResponse("Client Exchange Proxy client-list request failed", response.status)
        }
        ClientExchangeProxyConnector.parseWaitTimes(response.body)
      }
}

object ClientExchangeProxyConnector {
  private[connectors] def parseWaitTimes(body: String): ClientListWaitTimes = {
    if (body.trim.isEmpty) {
      ClientListWaitTimes.defaults
    } else {
      val factory = DocumentBuilderFactory.newInstance()
      factory.setNamespaceAware(true)
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
      factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
      factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
      val root = factory.newDocumentBuilder().parse(new InputSource(new StringReader(body))).getDocumentElement
      require(root.getLocalName == "AsynchronousProcessWaitTime", "Unexpected client-list wait-time response")

      def interval(value: String): Long = {
        val parsed = value.trim.toLong
        require(parsed > 0, "Client-list wait times must be positive")
        parsed
      }

      val browser =
        if (root.hasAttribute("browserInterval")) interval(root.getAttribute("browserInterval"))
        else ClientListWaitTimes.defaults.browserInvocationInterval
      val nodes = root.getChildNodes
      val intervals = (0 until nodes.getLength).iterator
        .map(nodes.item)
        .collect {
          case element: Element if element.getNodeType == Node.ELEMENT_NODE && element.getLocalName == "BusinessServiceInterval" =>
            interval(element.getTextContent)
        }
        .toList
      ClientListWaitTimes(browser, if (intervals.isEmpty) ClientListWaitTimes.defaults.businessServiceIntervals else intervals)
    }
  }
}
