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

import com.fasterxml.jackson.core.JsonParseException
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.github.tomakehurst.wiremock.http.Fault
import models.{AgentListCounts, AuthRequestItem, GetItemsResponse}
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsValue, Json}
import uk.gov.hmrc.http.{HeaderCarrier, JsValidationException, UpstreamErrorResponse}
import utils.WireMockHelper

class OnlineAgentAuthorisationsConnectorISpec
  extends AnyFreeSpec
    with Matchers
    with ScalaFutures
    with IntegrationPatience
    with GuiceOneAppPerSuite
    with WireMockHelper {

  implicit val hc: HeaderCarrier = HeaderCarrier()

  private val wireMockPort = 11111

  override protected val server: WireMockServer = new WireMockServer(wireMockConfig().port(wireMockPort))

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .configure(
        "microservice.services.online-agent-authorisations.protocol" -> "http",
        "microservice.services.online-agent-authorisations.host"     -> "localhost",
        "microservice.services.online-agent-authorisations.port"     -> wireMockPort
      )
      .build()

  private lazy val connector = app.injector.instanceOf[OnlineAgentAuthorisationsConnector]

  private val countAgentListsUrl = "/online-agent-authorisations/count-agent-lists"

  private val testAgentCode = "AGENTCODE1"

  private def requestBody(agentCode: String): String = Json.obj("agentCode" -> agentCode).toString()

  private val validCountsJson: JsValue = Json.obj(
    "unsubmitted" -> 2,
    "submitted"   -> 3
  )

  private def stubCountAgentLists(status: Int, body: String, agentCode: String = testAgentCode): Unit =
    server.stubFor(
      post(urlPathEqualTo(countAgentListsUrl))
        .withRequestBody(equalToJson(requestBody(agentCode)))
        .willReturn(
          aResponse()
            .withStatus(status)
            .withHeader("Content-Type", "application/json")
            .withBody(body)
        )
    )

  "OnlineAgentAuthorisationsConnector Integration Tests" - {

    "countAgentLists" - {

      "must return AgentListCounts when the backend returns 200 OK with valid JSON" in {
        stubCountAgentLists(200, validCountsJson.toString())

        val result = connector.countAgentLists(testAgentCode).futureValue

        result mustBe AgentListCounts(unsubmitted = 2, submitted = 3)

        server.verify(
          postRequestedFor(urlPathEqualTo(countAgentListsUrl))
            .withRequestBody(equalToJson(requestBody(testAgentCode)))
        )
      }

      "must return zero counts when the agent has no requests" in {
        stubCountAgentLists(200, Json.obj("unsubmitted" -> 0, "submitted" -> 0).toString(), agentCode = "NOREQUESTS")

        val result = connector.countAgentLists("NOREQUESTS").futureValue

        result mustBe AgentListCounts(unsubmitted = 0, submitted = 0)
      }

      "must throw UpstreamErrorResponse when the backend returns 400 Bad Request" in {
        stubCountAgentLists(400, "Invalid payload")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 400

        server.verify(postRequestedFor(urlPathEqualTo(countAgentListsUrl)))
      }

      "must throw UpstreamErrorResponse when the backend returns 401 Unauthorized" in {
        stubCountAgentLists(401, "Unauthorized")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 401
      }

      "must throw UpstreamErrorResponse when the backend returns 403 Forbidden" in {
        stubCountAgentLists(403, "Forbidden")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 403
      }

      "must throw UpstreamErrorResponse when the backend returns 404 Not Found" in {
        stubCountAgentLists(404, "Not Found")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 404
      }

      "must throw UpstreamErrorResponse when the backend returns 500 Internal Server Error" in {
        stubCountAgentLists(500, "Internal Server Error")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 500

        server.verify(postRequestedFor(urlPathEqualTo(countAgentListsUrl)))
      }

      "must throw UpstreamErrorResponse when the backend returns 502 Bad Gateway" in {
        stubCountAgentLists(502, "Bad Gateway")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 502
      }

      "must throw UpstreamErrorResponse when the backend returns 503 Service Unavailable" in {
        stubCountAgentLists(503, "Service Unavailable")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 503
      }

      "must handle connection errors when the backend is unavailable" in {
        server.stubFor(
          post(urlPathEqualTo(countAgentListsUrl))
            .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER))
        )

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe a[Throwable]
      }

      "must handle a malformed JSON response" in {
        stubCountAgentLists(200, "{invalid json}")

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe a[JsonParseException]
      }

      "must handle a JSON response with missing fields" in {
        stubCountAgentLists(200, Json.obj("unsubmitted" -> 2).toString())

        val result = connector.countAgentLists(testAgentCode).failed.futureValue

        result mustBe a[JsValidationException]
      }

      "must send the agent code as JSON" in {
        stubCountAgentLists(200, validCountsJson.toString())

        connector.countAgentLists(testAgentCode).futureValue

        server.verify(
          postRequestedFor(urlPathEqualTo(countAgentListsUrl))
            .withHeader("Content-Type", containing("application/json"))
            .withRequestBody(equalToJson(requestBody(testAgentCode)))
        )
      }

      "must make a POST request to the correct endpoint" in {
        stubCountAgentLists(200, validCountsJson.toString())

        connector.countAgentLists(testAgentCode).futureValue

        server.verify(1, postRequestedFor(urlPathEqualTo(countAgentListsUrl)))
      }

      "must not make multiple requests for a single call" in {
        stubCountAgentLists(200, validCountsJson.toString())

        connector.countAgentLists(testAgentCode).futureValue

        server.verify(1, postRequestedFor(urlPathEqualTo(countAgentListsUrl)))
        server.verify(0, getRequestedFor(anyUrl()))
      }
    }
  
    "getItems" - {

      val getItemsUrl  = "/online-agent-authorisations/get-items"
      val itemsRequest = Json.obj("agentId" -> testAgentCode, "status" -> 1, "startCount" -> 0, "incCount" -> 30).toString()

      def stubGetItems(status: Int, body: String): Unit =
        server.stubFor(
          post(urlPathEqualTo(getItemsUrl))
            .withRequestBody(equalToJson(itemsRequest))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body))
        )

      "must return the page when the backend returns 200 OK" in {
        stubGetItems(200, Json.obj("totalItems" -> 29, "requests" -> Json.arr(Json.obj("authReqId" -> 42, "service" -> "SA", "status" -> 1))).toString())

        connector.getItems(testAgentCode, 1, 0, 30).futureValue mustBe GetItemsResponse(29, Seq(AuthRequestItem(42, "SA", 1)))

        server.verify(1, postRequestedFor(urlPathEqualTo(getItemsUrl)).withRequestBody(equalToJson(itemsRequest)))
      }

      "must throw UpstreamErrorResponse when the backend returns 500 Internal Server Error" in {
        stubGetItems(500, "Internal Server Error")

        val result = connector.getItems(testAgentCode, 1, 0, 30).failed.futureValue

        result mustBe an[UpstreamErrorResponse]
        result.asInstanceOf[UpstreamErrorResponse].statusCode mustBe 500
      }

      "must handle connection errors when the backend is unavailable" in {
        server.stubFor(post(urlPathEqualTo(getItemsUrl)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)))

        connector.getItems(testAgentCode, 1, 0, 30).failed.futureValue mustBe a[Throwable]
      }

      "must handle a JSON response with missing fields" in {
        stubGetItems(200, Json.obj("requests" -> Json.arr()).toString())

        connector.getItems(testAgentCode, 1, 0, 30).failed.futureValue mustBe a[JsValidationException]
      }
    }

    "addItem" - {

      val addItemUrl = "/online-agent-authorisations/add-item"
      val request = models.AddItemRequest("SA0001", "SA", None, 1, testAgentCode, "UTR^1897676568|NINO^|POSTCODE^|ABROADSIGNAL^Y|", emailAddress = Some("test@example.com"), userId = "cred-123")
      val expectedBody =
        s"""{ "irAgentRef": "SA0001", "service": "SA", "agentOwnRef": null, "status": 1, "gwAgentId": "$testAgentCode",
           |  "knownFacts": "UTR^1897676568|NINO^|POSTCODE^|ABROADSIGNAL^Y|", "clientName": "", "authCode": "", "expiryDate": null,
           |  "tryCount": 0, "batchId": null, "batchDate": null, "emailAddress": "test@example.com", "channel": null, "userId": "cred-123" }""".stripMargin

      def stubAddItem(status: Int, body: String): Unit =
        server.stubFor(
          post(urlPathEqualTo(addItemUrl))
            .withRequestBody(equalToJson(expectedBody))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body))
        )

      "must send the request, with nulls, and return the request ID" in {
        stubAddItem(200, """{ "authReqId": 42 }""")

        connector.addItem(request).futureValue mustBe models.AddItemResponse(42)

        server.verify(1, postRequestedFor(urlPathEqualTo(addItemUrl)).withRequestBody(equalToJson(expectedBody)))
      }

      "must return -1 for a duplicate" in {
        stubAddItem(200, """{ "authReqId": -1 }""")

        connector.addItem(request).futureValue.isDuplicate mustBe true
      }

      "must throw UpstreamErrorResponse when the backend returns 500 Internal Server Error" in {
        stubAddItem(500, "Internal Server Error")

        connector.addItem(request).failed.futureValue mustBe an[UpstreamErrorResponse]
      }

      "must handle connection errors when the backend is unavailable" in {
        server.stubFor(post(urlPathEqualTo(addItemUrl)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)))

        connector.addItem(request).failed.futureValue mustBe a[Throwable]
      }
    }
  }
}
